package com.blogapp;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LegacyMigrationTest {
    @Test void baselineKeepsLegacyContentAndSequenceAcrossRestarts() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("TEST_DB_URL"),
                System.getenv("TEST_DB_USER"), System.getenv("TEST_DB_PASSWORD"));
        String schema = "legacy_" + UUID.randomUUID().toString().replace("-", "");
        var sql = new JdbcTemplate(source);
        sql.execute("create schema " + schema);
        source.setSchema(schema);
        sql.execute("""
                create sequence users_seq start 101 increment by 50;
                create table users(id integer primary key, user_name varchar(100), email varchar(255) unique,
                  password varchar(255), about varchar(255));
                create table user_roles(user_id integer references users(id), roles varchar(255));
                create table categories(category_id serial primary key, title varchar(100), description varchar(255));
                create table post(post_id serial primary key, post_title varchar(100), post_content varchar(10000),
                  creation_date timestamp, image_name varchar(255), category_id integer references categories(category_id),
                  user_id integer references users(id));
                create table comments(id serial primary key, content varchar(255), user_id integer references users(id),
                  post_id integer references post(post_id));
                insert into users(id,user_name,email) values (17,'Legacy','legacy@example.org');
                insert into user_roles values (17,'ROLE_USER');
                insert into categories(title) values ('Original');
                insert into post(post_title,post_content,user_id,category_id) values ('Original','Keep me',17,1);
                insert into comments(content,user_id,post_id) values ('Saved',17,1);
                """);
        for (int i = 0; i < 2; i++) {
            var migration = new SpringLiquibase();
            migration.setDataSource(source);
            migration.setDefaultSchema(schema);
            migration.setChangeLog("classpath:db/changelog/baseline.sql");
            migration.afterPropertiesSet();
        }
        assertEquals("PUBLISHED:PUBLIC:post-1", sql.queryForObject("select status || ':' || visibility || ':' || slug from post where post_id=1", String.class));
        assertEquals("Keep me", sql.queryForObject("select post_content from post where user_id=17", String.class));
        assertEquals("Saved", sql.queryForObject("select content from comments where post_id=1", String.class));
        assertEquals(0L, sql.queryForObject("select session_version from users where id=17", Long.class));
        assertEquals(101L, sql.queryForObject("select nextval('users_seq')", Long.class));
    }
}
