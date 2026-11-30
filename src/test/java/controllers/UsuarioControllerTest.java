package controllers;

import static org.junit.jupiter.api.Assertions.*;

import dao.UsuarioDao;
import database.SqlState;
import java.sql.SQLException;
import models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UsuarioControllerTest {

    static class UsuarioDaoFalso implements UsuarioDao {

        Usuario usuarioDoBanco;
        String loginRecebido;
        String senhaRecebida;
        String nomeSalvo;
        String loginSalvo;
        String senhaSalva;
        SQLException erroAoSalvar;

        @Override
        public Usuario autenticar(String login, String senha) {
            loginRecebido = login;
            senhaRecebida = senha;
            return usuarioDoBanco;
        }

        @Override
        public void salvar(String nome, String login, String senha) throws SQLException {
            if (erroAoSalvar != null) {
                throw erroAoSalvar;
            }
            nomeSalvo = nome;
            loginSalvo = login;
            senhaSalva = senha;
        }
    }

    private UsuarioDaoFalso dao;
    private UsuarioController controller;

    @BeforeEach
    void montarCenario() {
        dao = new UsuarioDaoFalso();
        controller = new UsuarioController(dao);
    }

    // ---------- autenticar ----------
    @Test
    @DisplayName("Login e senha corretos devolvem o usuário")
    void autenticaUsuarioValido() throws SQLException {
        dao.usuarioDoBanco = new Usuario("Administrador", "admin");

        Usuario usuario = controller.autenticar("admin", "admin");

        assertSame(dao.usuarioDoBanco, usuario);
        assertEquals("admin", dao.loginRecebido);
        assertEquals("admin", dao.senhaRecebida);
    }

    @Test
    @DisplayName("Espaços em volta do login são removidos, mas os da senha são mantidos")
    void autenticarAparaOLoginMasNaoASenha() throws SQLException {
        dao.usuarioDoBanco = new Usuario("Administrador", "admin");

        controller.autenticar("  admin  ", " senha ");

        assertEquals("admin", dao.loginRecebido);
        assertEquals(" senha ", dao.senhaRecebida);
    }

    @Test
    @DisplayName("Login ou senha que o banco não reconhece viram 'incorretos'")
    void recusaCredenciaisErradas() {
        dao.usuarioDoBanco = null;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.autenticar("admin", "errada"));
        assertEquals("Login ou senha incorretos.", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("Login em branco é recusado e o DAO nem é chamado")
    void recusaLoginEmBranco(String login) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.autenticar(login, "senha"));
        assertEquals("Login inválido: não pode ficar em branco!", e.getMessage());
        assertNull(dao.loginRecebido);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("Senha em branco é recusada e o DAO nem é chamado")
    void recusaSenhaEmBranco(String senha) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.autenticar("admin", senha));
        assertEquals("Senha inválida: não pode ficar em branco!", e.getMessage());
        assertNull(dao.loginRecebido);
    }

    @Test
    @DisplayName("Login e senha null são recusados")
    void recusaNull() {
        assertThrows(IllegalArgumentException.class, () -> controller.autenticar(null, "senha"));
        assertThrows(IllegalArgumentException.class, () -> controller.autenticar("admin", null));
    }

    // ---------- salvar ----------
    @Test
    @DisplayName("Salva usuário válido sem espaços sobrando no nome e no login")
    void salvaUsuarioValido() throws SQLException {
        controller.salvar("  Maria Silva ", " maria ", "123456");

        assertEquals("Maria Silva", dao.nomeSalvo);
        assertEquals("maria", dao.loginSalvo);
        assertEquals("123456", dao.senhaSalva);
    }

    @Test
    @DisplayName("Salvar com nome, login ou senha em branco é recusado")
    void salvarRecusaCamposEmBranco() {
        assertThrows(IllegalArgumentException.class, () -> controller.salvar("", "maria", "123"));
        assertThrows(IllegalArgumentException.class, () -> controller.salvar("Maria", " ", "123"));
        assertThrows(IllegalArgumentException.class, () -> controller.salvar("Maria", "maria", ""));
        assertNull(dao.loginSalvo);
    }

    @Test
    @DisplayName("Login repetido no banco (UNIQUE) vira mensagem amigável")
    void traduzLoginDuplicado() {
        dao.erroAoSalvar = new SQLException("duplicate key", SqlState.UNIQUE_VIOLATION);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.salvar("Maria", "maria", "123"));
        assertEquals("Já existe um usuário cadastrado com este login.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro do banco passa adiante")
    void repassaOutroErro() {
        dao.erroAoSalvar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.salvar("Maria", "maria", "123"));
    }
}
