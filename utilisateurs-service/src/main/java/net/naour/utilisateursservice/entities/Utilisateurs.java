package net.naour.utilisateursservice.entities;


import jakarta.persistence.*;
import lombok.*;

@Entity
@NoArgsConstructor
@AllArgsConstructor
@Data
@Builder
@Getter
@Setter
public class Utilisateurs {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id ;
    private String firstname ;
    private String lastname ;
    private String email;
    private String passwordHashed;
    @Enumerated(EnumType.STRING)
    private Role role;
}
