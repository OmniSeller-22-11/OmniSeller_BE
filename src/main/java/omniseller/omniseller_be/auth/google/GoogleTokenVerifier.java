package omniseller.omniseller_be.auth.google;

public interface GoogleTokenVerifier {

    String INVALID_TOKEN_MESSAGE = "Không xác thực được tài khoản Google";

    String DISABLED_MESSAGE = "Đăng nhập Google chưa được bật";

    GoogleIdentity verify(String idToken);
}
