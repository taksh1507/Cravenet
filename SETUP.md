# Cravenet - Setup Guide

## Step 1: Set Up the MySQL Databases

In `sql/02_restaurantes1_data.sql`, change the `@base` variable to the full path of
`app/resources/dishes/` on your computer. Then run both files **in order** in MySQL Workbench
or the MySQL command line:

1. `sql/01_cravenet_database.sql` creates `cravenet_database` with the `users` table.
2. `sql/02_restaurantes1_data.sql` creates `restaurantes1_data` with:
   - `restaurants` (36 restaurants)
   - `dishes` (18 dishes with image paths)
   - `restaurant_dish` (which restaurant serves which dish)
   - `price_data` (sample Swiggy and Zomato prices)
   - `orders` (placed orders)

> **Warning:** both files delete and recreate their tables, so running them again erases existing accounts and orders.

---

## Step 2: Create a MySQL Account for the App

Do not run the app as `root`. As an administrator, create an account that can only do what the app needs.
Choose your own password:

```sql
CREATE USER 'cravenet_app'@'localhost' IDENTIFIED BY '<choose-a-strong-password>';
GRANT SELECT, INSERT ON cravenet_database.users TO 'cravenet_app'@'localhost';
GRANT SELECT ON restaurantes1_data.* TO 'cravenet_app'@'localhost';
GRANT INSERT ON restaurantes1_data.orders TO 'cravenet_app'@'localhost';
```

---

## Step 3: Add Your Settings

Copy `.env.example` to `.env` in the project folder and fill it in. Git ignores `.env`.

| Setting | Required | Meaning |
|---------|----------|---------|
| `CRAVENET_DB_USER`, `CRAVENET_DB_PASSWORD` | Yes | The account from Step 2 |
| `CRAVENET_DB_HOST`, `CRAVENET_DB_PORT` | No | Default `localhost` and `3306` |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | No | Sends OTP codes. Set both or neither |
| `SMTP_HOST`, `SMTP_PORT` | No | Default Gmail, `smtp.gmail.com` and `587` |

Environment variables with the same names take priority over the file.

**Changing the database password:** run
`ALTER USER 'cravenet_app'@'localhost' IDENTIFIED BY '<new-password>';`, update `.env` and restart the app.

---

## Step 4: Run the App

You need JDK 21 or later, which JavaFX 23 requires. With Maven:

```bash
mvn compile javafx:run
```

In an IDE, add the JavaFX SDK using the VM arguments in `config/javafx-vm-args.txt` (adjust the path),
add the MySQL Connector/J and JavaMail libraries, compile to `app/bin`, and run `CravenetMain.java`.

**Login flow:**
1. Register a new account (User ID + Password + Email)
2. Enter the code sent to your email
3. Login → Select Location (Mumbai) → Search → Browse Dishes or Restaurants

---

## Step 5 (Optional): Turn On OTP Emails

Registration needs email. For Gmail, create an [app password](https://myaccount.google.com/apppasswords)
and set `SMTP_USERNAME` and `SMTP_PASSWORD` in `.env`.

To try the app without email, add a test user with the commented example at the end of
`sql/01_cravenet_database.sql`.
