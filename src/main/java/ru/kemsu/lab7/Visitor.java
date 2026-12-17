package ru.kemsu.lab7;

import java.util.List;

public class Visitor {
    private String name;
    private String surname;
    private String phone;
    private boolean subscribed;
    private List<Book> favoriteBooks;

    public Visitor() {
    }

    public Visitor(String name, String surname, String phone, boolean subscribed, List<Book> favoriteBooks) {
        this.name = name;
        this.surname = surname;
        this.phone = phone;
        this.subscribed = subscribed;
        this.favoriteBooks = favoriteBooks;
    }

    public String getName() {
        return name;
    }

    public String getSurname() {
        return surname;
    }

    public String getPhone() {
        return phone;
    }

    public boolean isSubscribed() {
        return subscribed;
    }

    public List<Book> getFavoriteBooks() {
        return favoriteBooks;
    }
}
