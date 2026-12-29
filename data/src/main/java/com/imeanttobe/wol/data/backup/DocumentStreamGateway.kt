package com.imeanttobe.wol.data.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DocumentWriteBytesResult {
    data object Success : DocumentWriteBytesResult

    data object Failed : DocumentWriteBytesResult
}

sealed interface DocumentReadBytesResult {
    data class Success(
        val bytes: ByteArray,
    ) : DocumentReadBytesResult

    data object TooLarge : DocumentReadBytesResult

    data object Failed : DocumentReadBytesResult
}

interface DocumentStreamGateway {
    suspend fun writeBytes(
        documentUri: String,
        bytes: ByteArray,
    ): DocumentWriteBytesResult

    suspend fun readBytes(
        documentUri: String,
        maxBytes: Int,
    ): DocumentReadBytesResult
}

@Singleton
class ContentResolverDocumentGateway internal constructor(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) : DocumentStreamGateway {
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        context = context,
        ioDispatcher = Dispatchers.IO,
    )

    override suspend fun writeBytes(
        documentUri: String,
        bytes: ByteArray,
    ): DocumentWriteBytesResult =
        withContext(ioDispatcher) {
            try {
                val uri = Uri.parse(documentUri)
                val outputStream =
                    openOutputStreamWithFallback(uri) ?: return@withContext DocumentWriteBytesResult.Failed
                outputStream.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
                DocumentWriteBytesResult.Success
            } catch (_: IOException) {
                DocumentWriteBytesResult.Failed
            } catch (_: SecurityException) {
                DocumentWriteBytesResult.Failed
            } catch (_: IllegalArgumentException) {
                DocumentWriteBytesResult.Failed
            } catch (_: UnsupportedOperationException) {
                DocumentWriteBytesResult.Failed
            }
        }

    override suspend fun readBytes(
        documentUri: String,
        maxBytes: Int,
    ): DocumentReadBytesResult =
        withContext(ioDispatcher) {
            try {
                val uri = Uri.parse(documentUri)
                val inputStream =
                    context.contentResolver.openInputStream(uri)
                        ?: return@withContext DocumentReadBytesResult.Failed
                inputStream.use { stream ->
                    readBoundedBytes(stream, maxBytes)
                }
            } catch (_: IOException) {
                DocumentReadBytesResult.Failed
            } catch (_: SecurityException) {
                DocumentReadBytesResult.Failed
            } catch (_: IllegalArgumentException) {
                DocumentReadBytesResult.Failed
            } catch (_: UnsupportedOperationException) {
                DocumentReadBytesResult.Failed
            }
        }

    private fun openOutputStreamWithFallback(uri: Uri): OutputStream? {
        val truncatedStream =
            try {
                context.contentResolver.openOutputStream(uri, WRITE_TRUNCATE_MODE)
            } catch (_: FileNotFoundException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: UnsupportedOperationException) {
                null
            }
        return truncatedStream ?: context.contentResolver.openOutputStream(uri)
    }

    private fun readBoundedBytes(
        stream: InputStream,
        maxBytes: Int,
    ): DocumentReadBytesResult {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(READ_BUFFER_SIZE)
        var totalRead = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) {
                break
            }
            totalRead += count
            if (totalRead > maxBytes) {
                return DocumentReadBytesResult.TooLarge
            }
            output.write(buffer, 0, count)
        }
        return DocumentReadBytesResult.Success(output.toByteArray())
    }

    private companion object {
        const val WRITE_TRUNCATE_MODE = "wt"
        const val READ_BUFFER_SIZE = 8 * 1024
    }
}
