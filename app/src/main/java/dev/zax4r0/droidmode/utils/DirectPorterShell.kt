package dev.zax4r0.droidmode.utils

import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import eu.darken.porter.sdk.PorterBackend
import eu.darken.porter.sdk.PorterConnection
import eu.darken.porter.sdk.extras.exec
import eu.darken.porter.sdk.extras.startProcess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * Routes shell commands directly through `porter_server` via `AppTransactions.NEW_PROCESS`
 * (`TRANSACTION_APP_BASE + 9 = 10009`) instead of spawning a dedicated ~100 MB `:porter_shell` JVM
 * per app. Falls back transparently to [PorterConnection.exec] / [PorterConnection.startProcess]
 * on older Porter servers or Shizuku.
 */
internal object DirectPorterShell {
    data class Result(val exitCode: Int, val output: String, val errors: String)

    private const val SERVICE_DESCRIPTOR = "eu.darken.porter.server.IPorterService"
    private const val TRANSACTION_NEW_PROCESS = 10009

    private class DirectRemoteProcess(private val binder: IBinder) {
        private fun transactPfd(code: Int): ParcelFileDescriptor {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(PROCESS_DESCRIPTOR)
                binder.transact(code, data, reply, 0)
                reply.readException()
                check(reply.readInt() != 0) { "Remote process returned null ParcelFileDescriptor" }
                ParcelFileDescriptor.CREATOR.createFromParcel(reply)
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        val outputStream: ParcelFileDescriptor get() = transactPfd(TX_GET_OUTPUT_STREAM)
        val inputStream: ParcelFileDescriptor get() = transactPfd(TX_GET_INPUT_STREAM)
        val errorStream: ParcelFileDescriptor get() = transactPfd(TX_GET_ERROR_STREAM)

        fun waitFor(): Int {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(PROCESS_DESCRIPTOR)
                binder.transact(TX_WAIT_FOR, data, reply, 0)
                reply.readException()
                reply.readInt()
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        fun destroy() {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(PROCESS_DESCRIPTOR)
                binder.transact(TX_DESTROY, data, reply, 0)
                reply.readException()
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        companion object {
            private const val PROCESS_DESCRIPTOR = "eu.darken.porter.server.IPorterRemoteProcess"
            private const val TX_GET_OUTPUT_STREAM = IBinder.FIRST_CALL_TRANSACTION + 1
            private const val TX_GET_INPUT_STREAM = IBinder.FIRST_CALL_TRANSACTION + 2
            private const val TX_GET_ERROR_STREAM = IBinder.FIRST_CALL_TRANSACTION + 3
            private const val TX_WAIT_FOR = IBinder.FIRST_CALL_TRANSACTION + 4
            private const val TX_DESTROY = IBinder.FIRST_CALL_TRANSACTION + 6
        }
    }

    private fun startDirect(
        connection: PorterConnection,
        command: Array<String>,
        dir: String?,
    ): DirectRemoteProcess? {
        if (connection.backend != PorterBackend.PORTER) return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(SERVICE_DESCRIPTOR)
            data.writeStringArray(command)
            data.writeStringArray(null)
            data.writeString(dir)
            val handled = connection.binder.transact(TRANSACTION_NEW_PROCESS, data, reply, 0)
            if (!handled) return null
            reply.readException()
            val binder = reply.readStrongBinder() ?: return null
            DirectRemoteProcess(binder)
        } catch (_: Throwable) {
            null
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    suspend fun exec(
        connection: PorterConnection,
        vararg command: String,
        dir: String? = null,
    ): Result = withContext(Dispatchers.IO) {
        val remote = startDirect(connection, arrayOf(*command), dir)
            ?: return@withContext connection.exec(*command, dir = dir).let {
                Result(it.exitCode, it.output, it.errors)
            }
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(remote.outputStream).close()
            val stderrPfd = remote.errorStream
            val stdoutPfd = remote.inputStream
            val stderrDef = async(Dispatchers.IO) {
                ParcelFileDescriptor.AutoCloseInputStream(stderrPfd).bufferedReader().use { it.readText() }
            }
            val stdout = ParcelFileDescriptor.AutoCloseInputStream(stdoutPfd).bufferedReader().use { it.readText() }
            val stderr = stderrDef.await()
            Result(remote.waitFor(), stdout, stderr)
        } catch (e: CancellationException) {
            runCatching { remote.destroy() }
            throw e
        } finally {
            runCatching { remote.destroy() }
        }
    }

    suspend fun streamLines(
        connection: PorterConnection,
        command: Array<String>,
        dir: String? = null,
        onLine: suspend (String) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        val remote = startDirect(connection, command, dir)
        if (remote == null) {
            val process = connection.startProcess(*command, dir = dir)
            val job = currentCoroutineContext()[kotlinx.coroutines.Job]
            val cancelHandle = job?.invokeOnCompletion { runCatching { process.destroy() } }
            return@withContext try {
                val reader = process.inputStream.bufferedReader()
                while (currentCoroutineContext().isActive) {
                    val line = runCatching { reader.readLine() }.getOrNull() ?: break
                    onLine(line)
                }
                runCatching { process.waitFor() }.getOrDefault(-1)
            } finally {
                cancelHandle?.dispose()
                runCatching { process.destroy() }
            }
        }

        val job = currentCoroutineContext()[kotlinx.coroutines.Job]
        val cancelHandle = job?.invokeOnCompletion { runCatching { remote.destroy() } }
        try {
            ParcelFileDescriptor.AutoCloseInputStream(remote.inputStream).bufferedReader().use { reader ->
                while (currentCoroutineContext().isActive) {
                    val line = runCatching { reader.readLine() }.getOrNull() ?: break
                    onLine(line)
                }
            }
            runCatching { remote.waitFor() }.getOrDefault(-1)
        } finally {
            cancelHandle?.dispose()
            runCatching { remote.destroy() }
        }
    }

    suspend fun installApk(
        connection: PorterConnection,
        file: File,
        userId: Int,
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val tmpPath = "/data/local/tmp/sidecar_install_${userId}_${System.currentTimeMillis()}.apk"
        val cmd = arrayOf(
            "sh", "-c",
            "cat > '$tmpPath' && chmod 644 '$tmpPath' && pm install -r -d --user $userId '$tmpPath'; RET=\$?; rm -f '$tmpPath'; exit \$RET"
        )
        val remote = startDirect(connection, cmd, "/")
        if (remote == null) {
            val process = connection.startProcess(*cmd, dir = "/")
            return@withContext pipeFileAndWait(
                file = file,
                stdin = process.outputStream,
                stdout = process.inputStream,
                stderr = process.errorStream,
                waitFor = { process.waitFor() },
                destroy = { process.destroy() },
            )
        }
        pipeFileAndWait(
            file = file,
            stdin = ParcelFileDescriptor.AutoCloseOutputStream(remote.outputStream),
            stdout = ParcelFileDescriptor.AutoCloseInputStream(remote.inputStream),
            stderr = ParcelFileDescriptor.AutoCloseInputStream(remote.errorStream),
            waitFor = { remote.waitFor() },
            destroy = { remote.destroy() },
        )
    }

    private suspend fun pipeFileAndWait(
        file: File,
        stdin: OutputStream,
        stdout: InputStream,
        stderr: InputStream,
        waitFor: () -> Int,
        destroy: () -> Unit,
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val outDef = async(Dispatchers.IO) { stdout.bufferedReader().use { it.readText() } }
            val errDef = async(Dispatchers.IO) { stderr.bufferedReader().use { it.readText() } }
            stdin.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                out.flush()
            }
            val code = waitFor()
            val output = (outDef.await() + "\n" + errDef.await()).trim()
            if (code != 0) false to output.ifBlank { "Exit code $code" } else true to output
        } finally {
            runCatching { destroy() }
        }
    }
}
