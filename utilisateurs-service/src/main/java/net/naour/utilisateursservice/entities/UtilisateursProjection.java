package net.naour.utilisateursservice.entities;


import org.springframework.data.rest.core.config.Projection;

@Projection(name="all" , types = Utilisateurs.class)
public interface UtilisateursProjection {
    String getFirstName();
    String getLastName();
    String getEmail();
    Role  getRole();
}
