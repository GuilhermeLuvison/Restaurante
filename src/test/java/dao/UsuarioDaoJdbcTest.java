package dao;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import database.ConexaoBanco;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import models.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UsuarioDaoJdbcTest extends BancoTesteBase {

    private final UsuarioDaoJdbc dao = new UsuarioDaoJdbc();

    private static String senhaGuardadaNoBanco(String login) throws SQLException {
        try (Connection conexao = ConexaoBanco.obter(); Statement stmt = conexao.createStatement();
                ResultSet rs = stmt.executeQuery("SELECT senha FROM usuarios WHERE login = '" + login + "'")) {
            rs.next();
            return rs.getString(1);
        }
    }

    @Test
    @DisplayName("Salvar e autenticar com a senha certa devolve o usuário")
    void salvaEAutentica() throws SQLException {
        dao.salvar("Maria Silva", "maria", "segredo123");

        Usuario usuario = dao.autenticar("maria", "segredo123");

        assertNotNull(usuario);
        assertEquals("Maria Silva", usuario.getNome());
        assertEquals("maria", usuario.getLogin());
        assertTrue(usuario.getCodigo() > 0);
    }

    @Test
    @DisplayName("A senha é guardada como hash SHA-256, nunca em texto puro")
    void senhaNaoFicaEmTextoPuro() throws SQLException {
        dao.salvar("Maria Silva", "maria", "segredo123");

        String guardada = senhaGuardadaNoBanco("maria");

        assertNotEquals("segredo123", guardada);
        assertEquals(64, guardada.length());
        assertTrue(guardada.matches("[0-9a-f]{64}"));
    }

    @Test
    @DisplayName("Mesma senha gera sempre o mesmo hash (valor conhecido do SHA-256 de 'admin')")
    void hashConhecido() throws SQLException {
        dao.salvar("Administrador", "admin", "admin");
        assertEquals("8c6976e5b5410415bde908bd4dee15dfb167a9c873fc4bb8a81f6f2ab448a918", senhaGuardadaNoBanco("admin"));
    }

    @Test
    @DisplayName("Usuário criado direto no SQL (como no inserts.sql) consegue entrar pelo Java")
    void hashDoSqlBateComOHashDoJava() throws SQLException {
        executar("INSERT INTO usuarios (nome, login, senha) VALUES ('Administrador', 'admin', encode(sha256('admin'::bytea), 'hex'))");

        assertNotNull(dao.autenticar("admin", "admin"));
    }

    @Test
    @DisplayName("Senha errada devolve null")
    void senhaErrada() throws SQLException {
        dao.salvar("Maria Silva", "maria", "segredo123");
        assertNull(dao.autenticar("maria", "outra"));
    }

    @Test
    @DisplayName("A senha diferencia maiúsculas de minúsculas")
    void senhaDiferenciaMaiusculas() throws SQLException {
        dao.salvar("Maria Silva", "maria", "Segredo");
        assertNull(dao.autenticar("maria", "segredo"));
        assertNotNull(dao.autenticar("maria", "Segredo"));
    }

    @Test
    @DisplayName("Login que não existe devolve null")
    void loginInexistente() throws SQLException {
        assertNull(dao.autenticar("ninguem", "qualquer"));
    }

    @Test
    @DisplayName("Login repetido é recusado pelo banco (UNIQUE, SQLState 23505)")
    void loginDuplicado() throws SQLException {
        dao.salvar("Maria", "maria", "123");
        SQLException e = assertThrows(SQLException.class, () -> dao.salvar("Outra Maria", "maria", "456"));
        assertEquals("23505", e.getSQLState());
    }
}
