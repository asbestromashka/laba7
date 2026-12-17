package ru.kemsu.lab7;

import com.google.gson.Gson;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class Main {
    public static void main(String[] args) {
        String url = "jdbc:h2:mem:lab7db;DB_CLOSE_DELAY=-1";
        String user = "sa";
        String password = "";

        try (Connection conn = DriverManager.getConnection(url, user, password)) {
            System.out.println("Подключено к БД");

            // Подготовка схемы и таблицы study.music
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE SCHEMA IF NOT EXISTS study");
            }

            try (InputStream is = Main.class.getResourceAsStream("/music-create.sql")) {
                String sqlScript = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                try (Statement stmt = conn.createStatement()) {
                    for (String part : sqlScript.split(";")) {
                        if (!part.trim().isEmpty()) {
                            stmt.execute(part);
                        }
                    }
                }
            }

            // № 1. Все композиции из study.music
            System.out.println("\n 1. Все композиции ");
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT id, name FROM study.music")) {
                while (rs.next()) {
                    System.out.println(rs.getInt("id") + " | " + rs.getString("name"));
                }
            }

            // № 2. Без букв m и t (без учета регистра)
            System.out.println("\n  2. Без букв m и t");
            String filterSql = "SELECT id, name FROM study.music WHERE LOWER(name) NOT LIKE '%m%' AND LOWER(name) NOT LIKE '%t%'";
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(filterSql)) {
                while (rs.next()) {
                    System.out.println(rs.getInt("id") + " | " + rs.getString("name"));
                }
            }

            // № 3. Добавляем свою любимую песню
            System.out.println("\n № 3. Добавление композиции ");
            String insertSongSql = "INSERT INTO study.music (id, name) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertSongSql)) {
                ps.setInt(1, 21);
                ps.setString(2, "Rammstein - Sonne");
                ps.executeUpdate();
                System.out.println("Песня добавлена!");
            }

            // № 4. Создаем таблицы и грузим уникальные данные из books.json
            System.out.println("\n № 4. Загрузка из books.json");
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE IF NOT EXISTS visitors (" +
                        "id INT AUTO_INCREMENT PRIMARY KEY, " +
                        "name VARCHAR(100), " +
                        "surname VARCHAR(100), " +
                        "phone VARCHAR(50) UNIQUE, " +
                        "subscribed BOOLEAN)");

                stmt.execute("CREATE TABLE IF NOT EXISTS books (" +
                        "id INT AUTO_INCREMENT PRIMARY KEY, " +
                        "name VARCHAR(255), " +
                        "author VARCHAR(255), " +
                        "publishing_year INT, " +
                        "isbn VARCHAR(50) UNIQUE, " +
                        "publisher VARCHAR(255))");
            }

            Visitor[] visitors;
            try (InputStream is = Main.class.getResourceAsStream("/books.json");
                 InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                Gson gson = new Gson();
                visitors = gson.fromJson(reader, Visitor[].class);
            }

            for (Visitor v : visitors) {
                // Проверяем уникальность посетителя по телефону
                boolean visitorExists = false;
                try (PreparedStatement checkPs = conn.prepareStatement("SELECT id FROM visitors WHERE phone = ?")) {
                    checkPs.setString(1, v.getPhone());
                    try (ResultSet rs = checkPs.executeQuery()) {
                        if (rs.next()) {
                            visitorExists = true;
                        }
                    }
                }

                if (!visitorExists) {
                    String insVisitor = "INSERT INTO visitors (name, surname, phone, subscribed) VALUES (?, ?, ?, ?)";
                    try (PreparedStatement ps = conn.prepareStatement(insVisitor)) {
                        ps.setString(1, v.getName());
                        ps.setString(2, v.getSurname());
                        ps.setString(3, v.getPhone());
                        ps.setBoolean(4, v.isSubscribed());
                        ps.executeUpdate();
                    }
                }

                // Добавляем книги, если такого ISBN еще нет
                if (v.getFavoriteBooks() != null) {
                    for (Book b : v.getFavoriteBooks()) {
                        boolean bookExists = false;
                        try (PreparedStatement checkBook = conn.prepareStatement("SELECT id FROM books WHERE isbn = ?")) {
                            checkBook.setString(1, b.getIsbn());
                            try (ResultSet rs = checkBook.executeQuery()) {
                                if (rs.next()) {
                                    bookExists = true;
                                }
                            }
                        }

                        if (!bookExists) {
                            String insBook = "INSERT INTO books (name, author, publishing_year, isbn, publisher) VALUES (?, ?, ?, ?, ?)";
                            try (PreparedStatement ps = conn.prepareStatement(insBook)) {
                                ps.setString(1, b.getName());
                                ps.setString(2, b.getAuthor());
                                ps.setInt(3, b.getPublishingYear());
                                ps.setString(4, b.getIsbn());
                                ps.setString(5, b.getPublisher());
                                ps.executeUpdate();
                            }
                        }
                    }
                }
            }
            System.out.println("Данные из JSON загружены без дублей.");

            // № 5. Сортировка книг по году издания
            System.out.println("\n  5. Книги по году издания");
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT name, author, publishing_year FROM books ORDER BY publishing_year")) {
                while (rs.next()) {
                    System.out.println(rs.getInt("publishing_year") + " - " + rs.getString("name") + " (" + rs.getString("author") + ")");
                }
            }

            // № 6. Книги до 2000 года
            System.out.println("\n 6. Книги до 2000 года");
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT name, author, publishing_year FROM books WHERE publishing_year < 2000")) {
                while (rs.next()) {
                    System.out.println(rs.getInt("publishing_year") + " - " + rs.getString("name") + " (" + rs.getString("author") + ")");
                }
            }

            // № 7. Добавляем себя и любимые книги, потом читаем и выводим
            System.out.println("\n 7. Себя и любимые книги ");
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO visitors (name, surname, phone, subscribed) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, "Семён");
                ps.setString(2, "Зайцев");
                ps.setString(3, "8-999-111-22-33");
                ps.setBoolean(4, true);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO books (name, author, publishing_year, isbn, publisher) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, "Мастер и Маргарита");
                ps.setString(2, "М. А. Булгаков");
                ps.setInt(3, 1967);
                ps.setString(4, "978-5-389-00100-1");
                ps.setString(5, "Азбука");
                ps.executeUpdate();

                ps.setString(1, "1984");
                ps.setString(2, "Джордж Оруэлл");
                ps.setInt(3, 1949);
                ps.setString(4, "978-5-17-080115-0");
                ps.setString(5, "АСТ");
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement("SELECT name, surname, phone, subscribed FROM visitors WHERE phone = ?")) {
                ps.setString(1, "8-999-111-22-33");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        System.out.println("Посетитель: " + rs.getString("name") + " " + rs.getString("surname") +
                                ", тел: " + rs.getString("phone") + ", подписка: " + rs.getBoolean("subscribed"));
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement("SELECT name, author, publishing_year FROM books WHERE isbn IN (?, ?)")) {
                ps.setString(1, "978-5-389-00100-1");
                ps.setString(2, "978-5-17-080115-0");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        System.out.println("Книга: " + rs.getString("name") + " — " + rs.getString("author") + " (" + rs.getInt("publishing_year") + ")");
                    }
                }
            }

            // № 8. Удаляем таблицы visitors и books
            System.out.println("\n № 8. Удаление таблиц");
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("DROP TABLE IF EXISTS books");
                stmt.execute("DROP TABLE IF EXISTS visitors");
                System.out.println("Таблицы books и visitors удалены.");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
