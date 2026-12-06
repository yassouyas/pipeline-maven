package tn.esprit.backend.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class EntrepriseDTO {
    private Long id;
    private String nom;
    private String adresse;
}
