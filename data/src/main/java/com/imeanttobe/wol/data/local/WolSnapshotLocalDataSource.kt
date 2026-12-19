package com.imeanttobe.wol.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.InterProcessCoordinator
import androidx.datastore.core.ReadScope
import androidx.datastore.core.Serializer
import androidx.datastore.core.Storage
import androidx.datastore.core.StorageConnection
import androidx.datastore.core.WriteScope
import androidx.datastore.core.createSingleProcessCoordinator
import androidx.datastore.core.use
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicBoolean

const val WOL_SNAPSHOT_FILE_NAME = "wol_snapshot.json"

class WolSnapshotLocalDataSource private constructor(
    private val snapshotFile: File,
    private val dataStore: DataStore<LocalWolSnapshot>,
    private val ioDispatcher: CoroutineDispatcher,
) {
    val data: Flow<LocalWolSnapshot>
        get() = dataStore.data

    suspend fun read(): LocalWolSnapshot =
        withContext(ioDispatcher) {
            dataStore.data.first()
        }

    suspend fun update(transform: suspend (LocalWolSnapshot) -> LocalWolSnapshot): LocalWolSnapshot =
        dataStore.updateData(transform)

    suspend fun resetToDefault(): LocalWolSnapshot =
        try {
            dataStore.updateData { LocalWolSnapshot() }
        } catch (_: CorruptionException) {
            withContext(ioDispatcher) {
                if (snapshotFile.exists() && !snapshotFile.delete()) {
                    throw IOException("Failed to delete corrupted snapshot file: ${snapshotFile.name}")
                }
            }
            dataStore.updateData { LocalWolSnapshot() }
        }

    companion object {
        fun create(
            snapshotFile: File,
            scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): WolSnapshotLocalDataSource {
            val dataStore =
                DataStoreFactory.create(
                    storage =
                        AtomicFileStorage(
                            serializer = WolSnapshotSerializer,
                            ioDispatcher = ioDispatcher,
                            produceFile = { snapshotFile },
                        ),
                    corruptionHandler = null,
                    scope = scope,
                )
            return WolSnapshotLocalDataSource(
                snapshotFile = snapshotFile,
                dataStore = dataStore,
                ioDispatcher = ioDispatcher,
            )
        }
    }
}

private class AtomicFileStorage<T>(
    private val serializer: Serializer<T>,
    private val ioDispatcher: CoroutineDispatcher,
    private val produceFile: () -> File,
) : Storage<T> {
    override fun createConnection(): StorageConnection<T> {
        val file = produceFile().canonicalFile
        return AtomicFileStorageConnection(
            file = file,
            serializer = serializer,
            ioDispatcher = ioDispatcher,
            coordinator = createSingleProcessCoordinator(file),
        )
    }
}

private class AtomicFileStorageConnection<T>(
    private val file: File,
    private val serializer: Serializer<T>,
    private val ioDispatcher: CoroutineDispatcher,
    override val coordinator: InterProcessCoordinator,
) : StorageConnection<T> {
    private val closed = AtomicBoolean(false)
    private val transactionMutex = Mutex()

    override suspend fun <R> readScope(block: suspend ReadScope<T>.(locked: Boolean) -> R): R {
        checkNotClosed()
        val locked = transactionMutex.tryLock()
        try {
            return AtomicFileReadScope(file, serializer, ioDispatcher).use { scope ->
                block(scope, locked)
            }
        } finally {
            if (locked) {
                transactionMutex.unlock()
            }
        }
    }

    override suspend fun writeScope(block: suspend WriteScope<T>.() -> Unit) {
        checkNotClosed()
        withContext(ioDispatcher) {
            createParentDirectories()
        }
        transactionMutex.withLock {
            val scratchFile = File("${file.absolutePath}.tmp")
            // Any Throwable (including CancellationException/Error) must clean up the temporary file before rethrowing.
            @Suppress("TooGenericExceptionCaught")
            try {
                AtomicFileWriteScope(scratchFile, serializer, ioDispatcher).use { scope ->
                    block(scope)
                }
                withContext(ioDispatcher) {
                    if (scratchFile.exists()) {
                        moveAtomically(scratchFile, file)
                    }
                }
            } catch (throwable: Throwable) {
                withContext(ioDispatcher + NonCancellable) {
                    if (scratchFile.exists()) {
                        scratchFile.delete()
                    }
                }
                throw throwable
            }
        }
    }

    override fun close() {
        closed.set(true)
    }

    private fun checkNotClosed() {
        check(!closed.get()) { "StorageConnection has already been disposed." }
    }

    private fun createParentDirectories() {
        val parent = file.parentFile ?: return
        parent.mkdirs()
        if (!parent.isDirectory) {
            throw IOException("Unable to create parent directories of $file")
        }
    }

    private fun moveAtomically(
        source: File,
        target: File,
    ) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }
}

private open class AtomicFileReadScope<T>(
    protected val file: File,
    protected val serializer: Serializer<T>,
    protected val ioDispatcher: CoroutineDispatcher,
) : ReadScope<T> {
    private val closed = AtomicBoolean(false)

    override suspend fun readData(): T {
        checkNotClosed()
        return withContext(ioDispatcher) {
            try {
                FileInputStream(file).use { stream ->
                    serializer.readFrom(stream)
                }
            } catch (exception: FileNotFoundException) {
                if (file.exists()) {
                    throw exception
                }
                serializer.defaultValue
            }
        }
    }

    override fun close() {
        closed.set(true)
    }

    protected fun checkNotClosed() {
        check(!closed.get()) { "This scope has already been closed." }
    }
}

private class AtomicFileWriteScope<T>(
    file: File,
    serializer: Serializer<T>,
    ioDispatcher: CoroutineDispatcher,
) : AtomicFileReadScope<T>(file, serializer, ioDispatcher),
    WriteScope<T> {
    override suspend fun writeData(value: T) {
        checkNotClosed()
        withContext(ioDispatcher) {
            FileOutputStream(file).use { stream ->
                serializer.writeTo(value, UncloseableOutputStream(stream))
                stream.fd.sync()
            }
        }
    }
}

private class UncloseableOutputStream(
    private val fileOutputStream: FileOutputStream,
) : OutputStream() {
    override fun write(b: Int) {
        fileOutputStream.write(b)
    }

    override fun write(b: ByteArray) {
        fileOutputStream.write(b)
    }

    override fun write(
        b: ByteArray,
        off: Int,
        len: Int,
    ) {
        fileOutputStream.write(b, off, len)
    }

    override fun flush() {
        fileOutputStream.flush()
    }

    override fun close() {
        // DataStore manages the underlying FileOutputStream lifecycle.
    }
}
