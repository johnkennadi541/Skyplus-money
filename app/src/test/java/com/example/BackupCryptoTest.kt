package com.example

import com.example.core.backup.BackupCrypto
import com.example.core.backup.CorruptBackupException
import com.example.core.backup.WrongPassphraseException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The backup file format.
 *
 * This is the one part of backup that cannot be fixed later by an update: a file written today must
 * open in a year, and a file that does not open must fail loudly rather than restore half a ledger.
 */
class BackupCryptoTest {

  private val passphrase = "ABCD-EFGH-JKLM-NPQR".toCharArray()

  @Test
  fun `a backup round trips`() {
    val plaintext = """{"accounts":[{"id":"a1","name":"HDFC"}]}""".toByteArray()
    val envelope = BackupCrypto.encrypt(passphrase, plaintext)
    val restored = BackupCrypto.decrypt(passphrase, envelope)
    assertArrayEquals(plaintext, restored)
  }

  @Test
  fun `an empty payload round trips`() {
    val envelope = BackupCrypto.encrypt(passphrase, ByteArray(0))
    assertEquals(0, BackupCrypto.decrypt(passphrase, envelope).size)
  }

  @Test
  fun `the wrong passphrase is refused, not silently accepted`() {
    val envelope = BackupCrypto.encrypt(passphrase, "ledger".toByteArray())
    val wrong = "ZZZZ-ZZZZ-ZZZZ-ZZZZ".toCharArray()
    val failure = runCatching { BackupCrypto.decrypt(wrong, envelope) }.exceptionOrNull()
    assertTrue("expected a wrong-passphrase error, got $failure", failure is WrongPassphraseException)
  }

  @Test
  fun `a tampered file is refused`() {
    val envelope = BackupCrypto.encrypt(passphrase, "ledger".toByteArray())
    // Flip one byte in the ciphertext: GCM must notice.
    envelope[envelope.size - 1] = (envelope[envelope.size - 1] + 1).toByte()
    val failure = runCatching { BackupCrypto.decrypt(passphrase, envelope) }.exceptionOrNull()
    assertTrue("expected a refusal, got $failure", failure is WrongPassphraseException)
  }

  @Test
  fun `a file that is not a backup is refused before any crypto runs`() {
    val failure =
      runCatching { BackupCrypto.decrypt(passphrase, "hello world, not a backup".toByteArray()) }
        .exceptionOrNull()
    assertTrue("expected a corrupt-file error, got $failure", failure is CorruptBackupException)
  }

  @Test
  fun `a truncated file is refused as corrupt, not as a wrong passphrase`() {
    val envelope = BackupCrypto.encrypt(passphrase, "ledger".toByteArray())
    val truncated = envelope.copyOfRange(0, envelope.size - 20)
    val failure = runCatching { BackupCrypto.decrypt(passphrase, truncated) }.exceptionOrNull()
    // Too short to hold a header and an authentication tag: that is a damaged file, and saying so
    // is more useful than blaming the passphrase.
    assertTrue("expected a corrupt-file error, got $failure", failure is CorruptBackupException)
  }

  @Test
  fun `the same content encrypts differently every time`() {
    val plaintext = "ledger".toByteArray()
    val first = BackupCrypto.encrypt(passphrase, plaintext)
    val second = BackupCrypto.encrypt(passphrase, plaintext)
    assertFalse("a fresh salt and iv are required", first.contentEquals(second))
    // Both must still open, which proves the difference is in the header, not the data.
    assertArrayEquals(plaintext, BackupCrypto.decrypt(passphrase, first))
    assertArrayEquals(plaintext, BackupCrypto.decrypt(passphrase, second))
  }

  @Test
  fun `generated passphrases are long and differ`() {
    val a = BackupCrypto.generatePassphrase()
    val b = BackupCrypto.generatePassphrase()
    assertNotEquals(a, b)
    assertEquals(24, a.length) // 20 characters plus 4 dashes
    assertTrue("no ambiguous characters", !a.contains('0') && !a.contains('O') && !a.contains('I'))
  }
}
