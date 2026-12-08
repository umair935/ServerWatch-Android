package com.serverwatch.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "users", indices = {@Index(value = "email", unique = true)})
public class User {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    @NonNull
    public String email = "";

    /** PBKDF2 hash of the password (Base64). The plain password is never stored. */
    @NonNull
    public String passwordHash = "";

    @NonNull
    public String salt = "";

    /** 0 when not provided. */
    public int age;

    public String phone;

    public long createdAt;
}
