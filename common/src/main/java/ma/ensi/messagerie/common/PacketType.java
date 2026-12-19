package ma.ensi.messagerie.common;

/** Types de paquets de la V1 (section 4 du doc de conception). La V2 en ajoute 4 pour les groupes. */
public enum PacketType {
    // Comptes
    REGISTER, LOGIN, LOGIN_OK, LOGOUT, USER_STATUS, PROFILE_PHOTO,
    // Messages et fichiers
    MESSAGE, MESSAGE_STATUS, MESSAGE_DELETE, HISTORY_REQUEST, HISTORY, FILE_REQUEST, FILE_DATA,
    // Appels
    CALL_START, CALL_INVITE, CALL_ACCEPT, CALL_REJECT, CALL_LEAVE, CALL_STATE,
    // Erreurs
    ERROR
}
