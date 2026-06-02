package com.example.backend.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FieldEncryptorTest {

    private static final String ENCRYPTION_KEY = "test-encryption-key-12345";

    private FieldEncryptor fieldEncryptor;

    @BeforeEach
    void setUp() {
        fieldEncryptor = new FieldEncryptor(ENCRYPTION_KEY);
    }

    @Test
    void encryptDecrypt_roundtrip_returnsOriginal() {
        String original = "hello world";
        String encrypted = fieldEncryptor.encrypt(original);
        String decrypted = fieldEncryptor.decrypt(encrypted);
        assertEquals(original, decrypted);
    }

    @Test
    void encryptedValue_isDifferentFromOriginal() {
        String original = "sensitive-data";
        String encrypted = fieldEncryptor.encrypt(original);
        assertNotEquals(original, encrypted);
    }

    @Test
    void differentValues_produceDifferentCiphertexts() {
        String encrypted1 = fieldEncryptor.encrypt("value1");
        String encrypted2 = fieldEncryptor.encrypt("value2");
        assertNotEquals(encrypted1, encrypted2);
    }

    @Test
    void sameValue_producesDifferentCiphertextsDueToRandomIV() {
        String original = "same-value";
        String encrypted1 = fieldEncryptor.encrypt(original);
        String encrypted2 = fieldEncryptor.encrypt(original);
        assertNotEquals(encrypted1, encrypted2);
        assertEquals(original, fieldEncryptor.decrypt(encrypted1));
        assertEquals(original, fieldEncryptor.decrypt(encrypted2));
    }

    @Test
    void decrypt_invalidCiphertext_throwsException() {
        String invalid = "ENC:not-valid-base64!!!";
        assertThrows(RuntimeException.class, () -> fieldEncryptor.decrypt(invalid));
    }

    @Test
    void encrypt_null_returnsNull() {
        assertNull(fieldEncryptor.encrypt(null));
    }

    @Test
    void encrypt_emptyString_returnsEmptyString() {
        assertEquals("", fieldEncryptor.encrypt(""));
    }

    @Test
    void decrypt_null_returnsNull() {
        assertNull(fieldEncryptor.decrypt(null));
    }

    @Test
    void decrypt_nonEncryptedValue_returnsAsIs() {
        String plain = "plaintext";
        assertEquals(plain, fieldEncryptor.decrypt(plain));
    }

    @Test
    void encryptedValue_hasENCprefix() {
        String encrypted = fieldEncryptor.encrypt("test");
        assertTrue(encrypted.startsWith("ENC:"));
    }

    @Test
    void isEncrypted_trueForEncryptedValue() {
        String encrypted = fieldEncryptor.encrypt("test");
        assertTrue(fieldEncryptor.isEncrypted(encrypted));
    }

    @Test
    void isEncrypted_falseForPlainValue() {
        assertFalse(fieldEncryptor.isEncrypted("plaintext"));
    }

    @Test
    void isEncrypted_falseForNull() {
        assertFalse(fieldEncryptor.isEncrypted(null));
    }

    @Test
    void constructor_blankKey_throws() {
        assertThrows(IllegalStateException.class, () -> new FieldEncryptor(""));
        assertThrows(IllegalStateException.class, () -> new FieldEncryptor("   "));
    }

    @Test
    void constructor_shortKey_throws() {
        assertThrows(IllegalStateException.class, () -> new FieldEncryptor("short"));
    }

    @Test
    void encryptDecrypt_chineseCharacters_roundtrip() {
        String original = "中文测试数据";
        String encrypted = fieldEncryptor.encrypt(original);
        String decrypted = fieldEncryptor.decrypt(encrypted);
        assertEquals(original, decrypted);
    }

    @Test
    void encryptDecrypt_longString_roundtrip() {
        String original = "a".repeat(10000);
        String encrypted = fieldEncryptor.encrypt(original);
        String decrypted = fieldEncryptor.decrypt(encrypted);
        assertEquals(original, decrypted);
    }
}
