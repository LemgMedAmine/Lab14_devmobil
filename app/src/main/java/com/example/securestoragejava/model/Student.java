package com.example.securestoragejava.model;

/*
 * Auteur: Lemghili Mohammed Amine
 * Modele simple utilise pour la sauvegarde JSON.
 */

public class Student {
    public final int id;
    public final String name;
    public final int age;

    public Student(int id, String name, int age) {
        this.id = id;
        this.name = name;
        this.age = age;
    }
}
