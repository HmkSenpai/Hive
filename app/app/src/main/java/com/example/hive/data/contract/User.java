package com.example.hive.data.contract;

/** Modèle User du contrat (protocol.md §4). */
public final class User {
    private final long id;
    private final String matricule;
    private final String nom;
    private final String prenom;
    private final String role;
    private final long salleId;

    public User(long id, String matricule, String nom, String prenom, String role, long salleId) {
        this.id = id;
        this.matricule = matricule;
        this.nom = nom;
        this.prenom = prenom;
        this.role = role;
        this.salleId = salleId;
    }

    public long getId() { return id; }
    public String getMatricule() { return matricule; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getRole() { return role; }
    public long getSalleId() { return salleId; }
}
