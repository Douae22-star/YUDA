package ma.ensi.messagerie.common;

import ma.ensi.messagerie.common.model.Utilisateur;

import java.io.Serializable;
import java.util.ArrayList;

/** Données de LOGIN_OK : le compte connecté et la liste de tous les contacts, avec qui est en ligne. */
public record ConnexionOk(Utilisateur moi, ArrayList<Utilisateur> contacts) implements Serializable {
}