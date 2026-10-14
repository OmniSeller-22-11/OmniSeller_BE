package omniseller.omniseller_be;

import org.springframework.boot.SpringApplication;

public class TestOmniSellerBeApplication {

    public static void main(String[] args) {
        SpringApplication.from(OmniSellerBeApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
