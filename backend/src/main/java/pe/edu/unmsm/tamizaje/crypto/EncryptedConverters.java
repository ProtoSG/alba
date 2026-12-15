package pe.edu.unmsm.tamizaje.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** JPA converters that encrypt a value into a TEXT column. Null stays null. */
public final class EncryptedConverters {
    private EncryptedConverters() {}

    abstract static class Base<T> implements AttributeConverter<T, String> {
        private final AesGcmCipher cipher;

        Base(AesGcmCipher cipher) { this.cipher = cipher; }

        abstract String write(T value);
        abstract T read(String text);

        @Override public String convertToDatabaseColumn(T value) {
            return value == null ? null : cipher.encrypt(write(value));
        }

        @Override public T convertToEntityAttribute(String stored) {
            return stored == null ? null : read(cipher.decrypt(stored));
        }
    }

    @Converter
    public static class OfString extends Base<String> {
        public OfString(AesGcmCipher c) { super(c); }
        @Override String write(String v) { return v; }
        @Override String read(String t) { return t; }
    }

    @Converter
    public static class OfInteger extends Base<Integer> {
        public OfInteger(AesGcmCipher c) { super(c); }
        @Override String write(Integer v) { return v.toString(); }
        @Override Integer read(String t) { return Integer.valueOf(t); }
    }

    @Converter
    public static class OfDouble extends Base<Double> {
        public OfDouble(AesGcmCipher c) { super(c); }
        @Override String write(Double v) { return v.toString(); }
        @Override Double read(String t) { return Double.valueOf(t); }
    }

    @Converter
    public static class OfBoolean extends Base<Boolean> {
        public OfBoolean(AesGcmCipher c) { super(c); }
        @Override String write(Boolean v) { return v.toString(); }
        @Override Boolean read(String t) { return Boolean.valueOf(t); }
    }
}
