package pe.edu.unmsm.tamizaje.crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class AesGcmCipherTest {
    static final String KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    final AesGcmCipher cipher = new AesGcmCipher(KEY);

    @Test
    void roundTrip() {
        for (String v : new String[] {"2", "Ñandú 7.5", "", "a".repeat(2000)}) {
            assertEquals(v, cipher.decrypt(cipher.encrypt(v)));
        }
    }

    @Test
    void ciphertextDiffersFromPlaintextAndBetweenEncryptions() {
        String a = cipher.encrypt("secret-answer");
        String b = cipher.encrypt("secret-answer");
        assertNotEquals("secret-answer", a);
        assertFalse(a.contains("secret-answer"));
        assertNotEquals(a, b);
    }

    @Test
    void tamperingFails() {
        byte[] raw = Base64.getDecoder().decode(cipher.encrypt("123"));
        raw[raw.length - 1] ^= 1;
        String tampered = Base64.getEncoder().encodeToString(raw);
        assertThrows(IllegalStateException.class, () -> cipher.decrypt(tampered));
        assertThrows(IllegalStateException.class, () -> cipher.decrypt("not base64 !!"));
        assertThrows(IllegalStateException.class, () -> cipher.decrypt("AAAA"));
    }

    @Test
    void otherKeyCannotDecrypt() {
        AesGcmCipher other = new AesGcmCipher(Base64.getEncoder().encodeToString(new byte[32]));
        String ct = cipher.encrypt("x");
        assertThrows(IllegalStateException.class, () -> other.decrypt(ct));
    }

    @Test
    void failsFastWhenKeyMissingOrInvalid() {
        var missing = assertThrows(IllegalStateException.class, () -> new AesGcmCipher(""));
        assertTrue(missing.getMessage().contains("DATA_ENCRYPTION_KEY"));
        assertThrows(IllegalStateException.class, () -> new AesGcmCipher(null));
        assertThrows(IllegalStateException.class, () -> new AesGcmCipher("%%%"));
        var shortKey = assertThrows(IllegalStateException.class,
                () -> new AesGcmCipher(Base64.getEncoder().encodeToString(new byte[16])));
        assertTrue(shortKey.getMessage().contains("32 bytes"));
    }

    @Test
    void convertersEncryptAndKeepNull() {
        var ints = new EncryptedConverters.OfInteger(cipher);
        assertNull(ints.convertToDatabaseColumn(null));
        assertNull(ints.convertToEntityAttribute(null));
        assertEquals(3, ints.convertToEntityAttribute(ints.convertToDatabaseColumn(3)));
        var dbl = new EncryptedConverters.OfDouble(cipher);
        assertEquals(7.5, dbl.convertToEntityAttribute(dbl.convertToDatabaseColumn(7.5)));
        var bool = new EncryptedConverters.OfBoolean(cipher);
        assertTrue(bool.convertToEntityAttribute(bool.convertToDatabaseColumn(true)));
        var str = new EncryptedConverters.OfString(cipher);
        assertEquals("FEMALE", str.convertToEntityAttribute(str.convertToDatabaseColumn("FEMALE")));
        assertNotEquals("FEMALE", str.convertToDatabaseColumn("FEMALE"));
    }
}
