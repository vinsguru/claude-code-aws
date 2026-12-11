-- Create the databases and users. Flyway in each service creates the tables and seed data.

CREATE USER user_db_user WITH PASSWORD 'user_db_password';
CREATE DATABASE user_db OWNER user_db_user;

CREATE USER movie_db_user WITH PASSWORD 'movie_db_password';
CREATE DATABASE movie_db OWNER movie_db_user;
