package omniseller.omniseller_be;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJpaRepositories(basePackages = "omniseller.omniseller_be")
@EnableScheduling
public class OmniSellerBeApplication {

    public static void main(String[] args) {
        SpringApplication.run(OmniSellerBeApplication.class, args);
    }

}
