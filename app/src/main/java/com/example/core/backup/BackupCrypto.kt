package com.example.core.backup

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * The encryption behind a backup file.
 *
 * A backup leaves the phone, so it is the one artefact that cannot rely on the Keystore: the
 * Keystore key never travels, and a file encrypted with it would be unopenable on a new phone. So
 * the file is encrypted with a key derived from a passphrase the user keeps.
 *
 * Format, byte for byte:
 * ```
 *   magic      8   "SKYPLUS1"
 *   version    1   1
 *   salt      16   random, per file
 *   iv        12   random, per file
 *   ciphertext …   AES-256-GCM, tag appended
 * ```
 *
 * The header is authenticated as associated data, so a file whose salt or version was edited fails
 * to open rather than decrypting into nonsense.
 *
 * PBKDF2-HMAC-SHA256 with 120,000 iterations. That is deliberately slow: a passphrase is the only
 * secret, and a fast hash would make a stolen backup cheap to attack offline.
 */
object BackupCrypto {

  private val MAGIC = "SKYPLUS1".toByteArray(Charsets.US_ASCII)
  private const val VERSION: Byte = 1
  private const val SALT_BYTES = 16
  private const val IV_BYTES = 12
  private const val KEY_BITS = 256
  private const val ITERATIONS = 120_000
  private const val TAG_BITS = 128

  private val random = SecureRandom()

  /** A passphrase with 100 bits of entropy, in an alphabet that survives being written down. */
  fun generatePassphrase(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val bytes = ByteArray(20)
    random.nextBytes(bytes)
    return buildString {
      bytes.forEachIndexed { index, byte ->
        if (index > 0 && index % 4 == 0) append('-')
        append(alphabet[(byte.toInt() and 0xFF) % alphabet.length])
      }
    }
  }

  fun encrypt(passphrase: CharArray, plaintext: ByteArray): ByteArray {
    require(passphrase.isNotEmpty()) { "A passphrase is required" }
    val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
    val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
    val key = deriveKey(passphrase, salt)

    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))

    val header = header(salt, iv)
    cipher.updateAAD(header)
    val ciphertext = cipher.doFinal(plaintext)

    return header + ciphertext
  }

  /**
   * Opens a backup file.
   *
   * @throws WrongPassphraseException when the passphrase is wrong or the file was altered. The two
   *   are deliberately the same error: telling an attacker which one it was is a gift.
   */
  fun decrypt(passphrase: CharArray, envelope: ByteArray): ByteArray {
    if (envelope.size < MAGIC.size + 1 + SALT_BYTES + IV_BYTES + TAG_BITS / 8) {
      throw CorruptBackupException("This file is too small to be a SkyPlus backup")
    }
    val magic = envelope.copyOfRange(0, MAGIC.size)
    if (!magic.contentEquals(MAGIC)) {
      throw CorruptBackupException("This is not a SkyPlus backup file")
    }
    val version = envelope[MAGIC.size]
    if (version != VERSION) {
      throw CorruptBackupException("This backup was written by a newer version of the app")
    }

    var offset = MAGIC.size + 1
    val salt = envelope.copyOfRange(offset, offset + SALT_BYTES)
    offset += SALT_BYTES
    val iv = envelope.copyOfRange(offset, offset + IV_BYTES)
    offset += IV_BYTES
    val ciphertext = envelope.copyOfRange(offset, envelope.size)
    val header = envelope.copyOfRange(0, MAGIC.size + 1 + SALT_BYTES + IV_BYTES)

    val key = deriveKey(passphrase, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
    cipher.updateAAD(header)

    return try {
      cipher.doFinal(ciphertext)
    } catch (_: javax.crypto.AEADBadTagException) {
      throw WrongPassphraseException("Wrong passphrase, or this file has been damaged")
    } catch (_: IllegalArgumentException) {
      throw CorruptBackupException("This backup file cannot be read")
    }
  }

  private fun header(salt: ByteArray, iv: ByteArray): ByteArray =
    MAGIC + byteArrayOf(VERSION) + salt + iv

  private fun deriveKey(passphrase: CharArray, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_BITS)
    return try {
      SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }
}

class WrongPassphraseException(message: String) : Exception(message)

class CorruptBackupException(message: String) : Exception(message)
