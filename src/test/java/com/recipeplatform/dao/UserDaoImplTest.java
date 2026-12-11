package com.recipeplatform.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.recipeplatform.TestDb;
import com.recipeplatform.model.User;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link UserDaoImpl} against a temporary SQLite database. */
class UserDaoImplTest {

    private TestDb testDb;
    private UserDao userDao;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        userDao = new UserDaoImpl();
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void createFindAndUpdateUser() throws SQLException {
        int id = userDao.create("Alice", "alice@example.com", "hash1", "USER");
        assertTrue(id > 0);
        assertEquals(1, userDao.count());

        User byEmail = userDao.findByEmail("alice@example.com");
        assertNotNull(byEmail);
        assertEquals(id, byEmail.getId());
        assertEquals("Alice", byEmail.getName());
        assertEquals("USER", byEmail.getRole());

        User byId = userDao.findById(id);
        assertNotNull(byId);
        assertEquals("alice@example.com", byId.getEmail());

        assertEquals(1, userDao.updateName(id, "Alice Updated"));
        userDao.updatePasswordHash(id, "hash2");

        User updated = userDao.findById(id);
        assertEquals("Alice Updated", updated.getName());
        assertEquals("hash2", updated.getPasswordHash());

        assertNull(userDao.findByEmail("missing@example.com"));
        assertNull(userDao.findById(9999));

        userDao.create("Bob", "bob@example.com", "hash3", "ADMIN");
        List<User> all = userDao.findAll();
        assertEquals(2, all.size());
        assertEquals("alice@example.com", all.get(0).getEmail());
        assertEquals("bob@example.com", all.get(1).getEmail());
    }

    @Test
    void duplicateEmailIsRejected() throws SQLException {
        userDao.create("Alice", "dup@example.com", "hash1", "USER");
        assertThrows(SQLException.class, () ->
                userDao.create("Alice Two", "dup@example.com", "hash2", "USER"));
    }
}
