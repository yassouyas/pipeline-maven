package tn.esprit.backend.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class EquipeDTO {
    private Long id;
    private String nom;
    private String specialite;
}
