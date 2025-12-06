package net.naour.utilisateursservice;

import net.naour.utilisateursservice.entities.Role;
import net.naour.utilisateursservice.entities.Utilisateurs;
import net.naour.utilisateursservice.repository.UtilisateursRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class UtilisateursServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UtilisateursServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(UtilisateursRepository utilisateursRepository) {
        return args -> {
            PasswordEncoder encoder = new BCryptPasswordEncoder();

            utilisateursRepository.save(Utilisateurs.builder()
                    .firstname("Houssameddine")
                    .lastname("Chekkal")
                    .email("houssame@gmail.com")
                    .passwordHashed(encoder.encode("1111"))
                    .role(Role.USERS)
                    .build());

            utilisateursRepository.save(Utilisateurs.builder()
                    .firstname("Fahd")
                    .lastname("Jabbar")
                    .email("fahd@gmail.com")
                    .passwordHashed(encoder.encode("2222"))
                    .role(Role.USERS)
                    .build());

            utilisateursRepository.save(Utilisateurs.builder()
                    .firstname("Mohamed-Idriss")
                    .lastname("Naour")
                    .email("naour@gmail.com")
                    .passwordHashed(encoder.encode("3333"))
                    .role(Role.USERS)
                    .build());

            utilisateursRepository.save(Utilisateurs.builder()
                    .firstname("Walid")
                    .lastname("Bahad")
                    .email("walid@gmail.com")
                    .passwordHashed(encoder.encode("4444"))
                    .role(Role.ADMIN)
                    .build());

            utilisateursRepository.findAll().forEach(c -> {
                System.out.println("***********************");
                System.out.println(c.getId());
                System.out.println(c.getFirstname());
                System.out.println(c.getLastname());
                System.out.println(c.getEmail());
                System.out.println(c.getPasswordHashed());
                System.out.println("***********************");
            });


        };
    }
}