package ma.ensi.messagerie.common;

import java.io.Serializable;

/** Données de REGISTER et de LOGIN. nomAffiche ne sert qu'à l'inscription (null pour LOGIN). */
public record Identifiants(String username, String motDePasse, String nomAffiche) implements Serializable {
}