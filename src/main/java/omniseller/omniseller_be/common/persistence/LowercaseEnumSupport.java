package omniseller.omniseller_be.common.persistence;

final class LowercaseEnumSupport {

    private LowercaseEnumSupport() {
    }

    static <E extends Enum<E>> String toDb(E value) {
        return value == null ? null : value.name().toLowerCase();
    }

    static <E extends Enum<E>> E fromDb(Class<E> type, String dbValue) {
        return dbValue == null ? null : Enum.valueOf(type, dbValue.toUpperCase());
    }
}
