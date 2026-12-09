package omniseller.omniseller_be.auth.dto.response;

public record GoogleAuthResult(AuthWithRefresh auth, boolean newUser) {}
