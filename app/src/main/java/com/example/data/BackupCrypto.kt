package com.example.data

import android.util.Base64
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.security.spec.InvalidKeySpecException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupPasswordRequiredException : Exception("Файл защищён паролем. Введите пароль.")
class BackupWrongPasswordException : Exception("Неверный пароль или повреждённая защищённая резервная копия.")
class BackupCorruptedException(message: String) : Exception(message)

enum class BackupContainerFormat { ZIP, ENCRYPTED, UNKNOWN }

/**
 * Контейнер защищённой резервной копии Velaris.
 *
 * Формат: MAGIC ("VELARISENC1\n") + 4 байта длины заголовка (big-endian) + JSON-заголовок + AES-GCM шифртекст.
 * Ключ выводится из пароля через PBKDF2-HMAC-SHA256 (случайная соль 16 байт),
 * для AES-GCM используется случайный nonce 12 байт. Заголовок входит в AAD и защищён от изменения.
 * Пароль нигде не сохраняется и не логируется.
 */
object BackupCrypto {
    private val MAGIC = "VELARISENC1\n".toByteArray(Charsets.US_ASCII)
    private const val HEADER_MAX_BYTES = 4096
    private const val CONTAINER_VERSION = 1
    const val PBKDF2_ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val MAX_ENCRYPTED_FILE_BYTES = 120L * 1024L * 1024L

    private val secureRandom = SecureRandom()

    fun detectFormat(input: BufferedInputStream): BackupContainerFormat {
        input.mark(MAGIC.size + 2)
        val prefix = ByteArray(MAGIC.size)
        val read = readUpTo(input, prefix, 0, prefix.size)
        input.reset()
        if (read >= 2 && prefix[0] == 0x50.toByte() && prefix[1] == 0x4B.toByte()) {
            return BackupContainerFormat.ZIP
        }
        if (read == MAGIC.size && prefix.contentEquals(MAGIC)) {
            return BackupContainerFormat.ENCRYPTED
        }
        return BackupContainerFormat.UNKNOWN
    }

    fun encryptFileToStream(
        plainZipFile: File,
        output: OutputStream,
        password: CharArray,
        manifestFormatVersion: Int,
    ) {
        require(password.isNotEmpty()) { "Пароль не может быть пустым." }
        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(secureRandom::nextBytes)
        val keyBytes = deriveKey(password, salt, PBKDF2_ITERATIONS)
        try {
            val header = JSONObject().apply {
                put("containerVersion", CONTAINER_VERSION)
                put("formatVersion", manifestFormatVersion)
                put("kdf", "PBKDF2WithHmacSHA256")
                put("iterations", PBKDF2_ITERATIONS)
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                put("cipher", "AES/GCM/NoPadding")
                put("nonce", Base64.encodeToString(nonce, Base64.NO_WRAP))
                put("keyBits", KEY_BITS)
                put("tagBits", TAG_BITS)
            }.toString().toByteArray(Charsets.UTF_8)
            require(header.size <= HEADER_MAX_BYTES) { "Слишком большой заголовок защищённой копии." }
            val lengthBytes = byteArrayOf(
                (header.size ushr 24).toByte(),
                (header.size ushr 16).toByte(),
                (header.size ushr 8).toByte(),
                header.size.toByte(),
            )
            val aad = ByteArrayOutputStream().apply {
                write(MAGIC)
                write(lengthBytes)
                write(header)
            }.toByteArray()

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, nonce),
            )
            cipher.updateAAD(aad)

            output.write(MAGIC)
            output.write(lengthBytes)
            output.write(header)
            plainZipFile.inputStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    val encrypted = cipher.update(buffer, 0, read)
                    if (encrypted != null && encrypted.isNotEmpty()) output.write(encrypted)
                }
            }
            val tail = cipher.doFinal()
            if (tail.isNotEmpty()) output.write(tail)
            output.flush()
        } finally {
            keyBytes.fill(0)
        }
    }


    /**
     * Шифрует ZIP-поток без создания временного незашифрованного файла на диске.
     * [writePlaintext] должен записать ZIP-записи в переданный ZipOutputStream и завершить архив.
     */
    fun encryptStreamToStream(
        password: CharArray,
        manifestFormatVersion: Int,
        output: OutputStream,
        writePlaintext: (java.util.zip.ZipOutputStream) -> Unit,
    ) {
        require(password.isNotEmpty()) { "Пароль не может быть пустым." }
        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(secureRandom::nextBytes)
        val keyBytes = deriveKey(password, salt, PBKDF2_ITERATIONS)
        try {
            val header = JSONObject().apply {
                put("containerVersion", CONTAINER_VERSION)
                put("formatVersion", manifestFormatVersion)
                put("kdf", "PBKDF2WithHmacSHA256")
                put("iterations", PBKDF2_ITERATIONS)
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                put("cipher", "AES/GCM/NoPadding")
                put("nonce", Base64.encodeToString(nonce, Base64.NO_WRAP))
                put("keyBits", KEY_BITS)
                put("tagBits", TAG_BITS)
            }.toString().toByteArray(Charsets.UTF_8)
            require(header.size <= HEADER_MAX_BYTES) { "Слишком большой заголовок защищённой копии." }
            val lengthBytes = byteArrayOf(
                (header.size ushr 24).toByte(),
                (header.size ushr 16).toByte(),
                (header.size ushr 8).toByte(),
                header.size.toByte(),
            )
            val aad = ByteArrayOutputStream().apply {
                write(MAGIC)
                write(lengthBytes)
                write(header)
            }.toByteArray()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, nonce),
            )
            cipher.updateAAD(aad)
            output.write(MAGIC)
            output.write(lengthBytes)
            output.write(header)
            val nonClosing = object : FilterOutputStream(output) {
                override fun close() {
                    flush()
                }
            }
            val cipherOut = javax.crypto.CipherOutputStream(nonClosing, cipher)
            java.util.zip.ZipOutputStream(cipherOut).use { zip ->
                writePlaintext(zip)
                zip.finish()
                zip.flush()
            }
            output.flush()
        } finally {
            keyBytes.fill(0)
        }
    }

    /**
     * Расшифровывает контейнер в [outputFile]. При ошибке частично записанный файл удаляется.
     */
    fun decryptToFile(
        input: InputStream,
        outputFile: File,
        password: CharArray?,
        onBytesLimit: (Long) -> Unit = {},
    ) {
        val header = readHeader(input)
        if (password == null || password.isEmpty()) throw BackupPasswordRequiredException()
        val keyBytes = deriveKey(password, header.salt, header.iterations)
        var output: FileOutputStream? = null
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(header.tagBits, header.nonce),
            )
            cipher.updateAAD(header.aad)
            output = FileOutputStream(outputFile)
            val buffer = ByteArray(16 * 1024)
            var totalCipherBytes = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                totalCipherBytes += read
                if (totalCipherBytes > MAX_ENCRYPTED_FILE_BYTES) {
                    throw BackupCorruptedException("Размер защищённой резервной копии превышает допустимый лимит.")
                }
                if (read > 0) {
                    val decrypted = cipher.update(buffer, 0, read)
                    if (decrypted != null && decrypted.isNotEmpty()) output.write(decrypted)
                }
            }
            val tail = try {
                cipher.doFinal()
            } catch (e: AEADBadTagException) {
                throw BackupWrongPasswordException()
            } catch (e: GeneralSecurityException) {
                throw BackupCorruptedException("Не удалось проверить целостность защищённой копии.")
            }
            if (tail.isNotEmpty()) output.write(tail)
            output.flush()
            onBytesLimit(outputFile.length())
        } catch (e: BackupWrongPasswordException) {
            output?.close()
            output = null
            outputFile.delete()
            throw e
        } catch (e: Exception) {
            output?.close()
            output = null
            outputFile.delete()
            throw e
        } finally {
            output?.close()
            keyBytes.fill(0)
        }
    }

    private fun readHeader(input: InputStream): Header {
        val magic = ByteArray(MAGIC.size)
        if (readUpTo(input, magic, 0, magic.size) != magic.size || !magic.contentEquals(MAGIC)) {
            throw BackupCorruptedException("Файл не является защищённой резервной копией Velaris.")
        }
        val lengthBytes = ByteArray(4)
        if (readUpTo(input, lengthBytes, 0, 4) != 4) {
            throw BackupCorruptedException("Повреждён заголовок защищённой копии.")
        }
        val headerLen = ((lengthBytes[0].toInt() and 0xFF) shl 24) or
            ((lengthBytes[1].toInt() and 0xFF) shl 16) or
            ((lengthBytes[2].toInt() and 0xFF) shl 8) or
            (lengthBytes[3].toInt() and 0xFF)
        if (headerLen !in 1..HEADER_MAX_BYTES) {
            throw BackupCorruptedException("Повреждён заголовок защищённой копии.")
        }
        val headerBytes = ByteArray(headerLen)
        if (readUpTo(input, headerBytes, 0, headerLen) != headerLen) {
            throw BackupCorruptedException("Повреждён заголовок защищённой копии.")
        }
        val obj = runCatching { JSONObject(String(headerBytes, Charsets.UTF_8)) }
            .getOrElse { throw BackupCorruptedException("Повреждён заголовок защищённой копии.") }
        require(obj.optInt("containerVersion", -1) == CONTAINER_VERSION) {
            "Неподдерживаемая версия защищённой резервной копии."
        }
        require(obj.optString("kdf") == "PBKDF2WithHmacSHA256") {
            "Неподдерживаемый способ защиты паролем."
        }
        require(obj.optString("cipher") == "AES/GCM/NoPadding") {
            "Неподдерживаемый алгоритм шифрования копии."
        }
        val iterations = obj.optInt("iterations", -1)
        require(iterations in 100_000..2_000_000) { "Недопустимые параметры защищённой копии." }
        require(obj.optInt("keyBits", -1) == KEY_BITS) { "Недопустимые параметры ключа копии." }
        val tagBits = obj.optInt("tagBits", -1)
        require(tagBits in setOf(96, 104, 112, 120, 128)) { "Недопустимые параметры защиты целостности." }
        val salt = runCatching { Base64.decode(obj.getString("salt"), Base64.NO_WRAP) }
            .getOrElse { throw BackupCorruptedException("Повреждён заголовок защищённой копии.") }
        val nonce = runCatching { Base64.decode(obj.getString("nonce"), Base64.NO_WRAP) }
            .getOrElse { throw BackupCorruptedException("Повреждён заголовок защищённой копии.") }
        require(salt.size in 16..64) { "Повреждён заголовок защищённой копии." }
        require(nonce.size in 12..16) { "Повреждён заголовок защищённой копии." }
        val aad = ByteArrayOutputStream().apply {
            write(MAGIC)
            write(lengthBytes)
            write(headerBytes)
        }.toByteArray()
        return Header(
            salt = salt,
            nonce = nonce,
            iterations = iterations,
            tagBits = tagBits,
            aad = aad,
        )
    }

    private data class Header(
        val salt: ByteArray,
        val nonce: ByteArray,
        val iterations: Int,
        val tagBits: Int,
        val aad: ByteArray,
    )

    internal fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        return try {
            val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .encoded
            } finally {
                spec.clearPassword()
            }
        } catch (e: NoSuchAlgorithmException) {
            pbkdf2HmacSha256(password, salt, iterations)
        } catch (e: InvalidKeySpecException) {
            pbkdf2HmacSha256(password, salt, iterations)
        }
    }

    internal fun deriveKeyFallbackForTests(password: CharArray, salt: ByteArray, iterations: Int): ByteArray =
        pbkdf2HmacSha256(password, salt, iterations)

    /** Стандартная схема PBKDF2-HMAC-SHA256 (RFC 8018) для Android 24–25 без JCE-реализации. */
    private fun pbkdf2HmacSha256(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val passwordBytes = String(password).toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
        val out = ByteArray(KEY_BITS / 8)
        val blockIndex = ByteArray(4) { 0 }
        blockIndex[3] = 1
        mac.update(salt)
        mac.update(blockIndex)
        var u = mac.doFinal()
        val t = u.copyOf()
        for (i in 2..iterations) {
            u = mac.doFinal(u)
            for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
        }
        System.arraycopy(t, 0, out, 0, out.size)
        passwordBytes.fill(0)
        return out
    }

    private fun readUpTo(input: InputStream, buffer: ByteArray, offset: Int, length: Int): Int {
        var total = 0
        while (total < length) {
            val read = input.read(buffer, offset + total, length - total)
            if (read < 0) break
            total += read
        }
        return total
    }
}
