package com.interior.model;

public class Client {
    public int id;
    public String name;
    public String phone;
    public String email;
    public String city;

    public Client() {}

    public Client(int id, String name, String phone, String email, String city) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.city = city;
    }
}
