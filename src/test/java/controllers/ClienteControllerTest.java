package controllers;

import static org.junit.jupiter.api.Assertions.*;

import dao.ClienteDao;
import database.SqlState;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import models.Cliente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import utils.Formatador;

class ClienteControllerTest {

    // DAO falso: guarda o que o controller mandou e devolve respostas combinadas, sem tocar no banco
    static class ClienteDaoFalso implements ClienteDao {

        Cliente cadastrado;
        Cliente atualizado;
        Integer removido;
        String termoBuscado;
        SQLException erroAoCadastrar;
        boolean atualizarRetorna = true;
        boolean removerRetorna = true;
        List<Cliente> lista = new ArrayList<>();

        @Override
        public void cadastrar(Cliente cliente) throws SQLException {
            if (erroAoCadastrar != null) {
                throw erroAoCadastrar;
            }
            cadastrado = cliente;
        }

        @Override
        public List<Cliente> listar() {
            return lista;
        }

        @Override
        public List<Cliente> buscarPorNome(String termo) {
            termoBuscado = termo;
            return lista;
        }

        @Override
        public boolean atualizar(Cliente cliente) {
            atualizado = cliente;
            return atualizarRetorna;
        }

        @Override
        public boolean remover(int codigo) {
            removido = codigo;
            return removerRetorna;
        }
    }

    private ClienteDaoFalso dao;
    private ClienteController controller;

    @BeforeEach
    void montarCenario() {
        dao = new ClienteDaoFalso();
        controller = new ClienteController(dao);
    }

    private static String dataComIdade(int anos, int diasAMais) {
        return LocalDate.now().minusYears(anos).plusDays(diasAMais).format(Formatador.FORMATO_DATA);
    }

    private IllegalArgumentException cadastrarEEsperarErro(String nome, String cpf, String nascimento) {
        return assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(nome, cpf, "51 99999-0000", "a@b.com", nascimento));
    }

    // ---------- cadastrar: caminho feliz ----------
    @Test
    @DisplayName("Cadastra cliente válido e entrega ao DAO o CPF só com dígitos")
    void cadastraClienteValido() throws SQLException {
        controller.cadastrar("Ana Souza", "123.456.789-01", "51 99123-4567", "ana@email.com", "14/03/1995");

        assertNotNull(dao.cadastrado);
        assertEquals("Ana Souza", dao.cadastrado.getNome());
        assertEquals("12345678901", dao.cadastrado.getCpf());
        assertEquals("51 99123-4567", dao.cadastrado.getTelefone());
        assertEquals("ana@email.com", dao.cadastrado.getEmail());
        assertEquals("14/03/1995", dao.cadastrado.getDataNascimento());
    }

    // ---------- cadastrar: nome ----------
    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("Nome em branco é recusado e o DAO nem é chamado")
    void recusaNomeEmBranco(String nome) {
        IllegalArgumentException e = cadastrarEEsperarErro(nome, "12345678901", "14/03/1995");
        assertEquals("Nome inválido: não pode ficar em branco!", e.getMessage());
        assertNull(dao.cadastrado);
    }

    // ---------- cadastrar: CPF ----------
    @Test
    @DisplayName("CPF com exatamente 11 dígitos (borda) é aceito")
    void aceitaCpfComOnzeDigitos() throws SQLException {
        controller.cadastrar("Ana", "12345678901", null, null, "14/03/1995");
        assertEquals("12345678901", dao.cadastrado.getCpf());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567890", "123456789012", "123"})
    @DisplayName("CPF com 10 ou 12 dígitos (bordas) é recusado")
    void recusaCpfComTamanhoErrado(String cpf) {
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", cpf, "14/03/1995");
        assertEquals("CPF inválido: deve conter 11 dígitos!", e.getMessage());
        assertNull(dao.cadastrado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "...---"})
    @DisplayName("CPF vazio, só com espaços ou só com símbolos é recusado")
    void recusaCpfSemDigitos(String cpf) {
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", cpf, "14/03/1995");
        assertEquals("CPF inválido: não pode ficar em branco!", e.getMessage());
    }

    @Test
    @DisplayName("CPF null é recusado")
    void recusaCpfNull() {
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", null, "14/03/1995");
        assertEquals("CPF inválido: não pode ficar em branco!", e.getMessage());
    }

    // ---------- cadastrar: data de nascimento ----------
    @Test
    @DisplayName("Cliente que faz 18 anos hoje (borda) é aceito")
    void aceitaClienteQueFazDezoitoAnosHoje() throws SQLException {
        controller.cadastrar("Ana", "12345678901", null, null, dataComIdade(18, 0));
        assertNotNull(dao.cadastrado);
    }

    @Test
    @DisplayName("Cliente que faz 18 anos amanhã (borda) é recusado")
    void recusaClienteQueFazDezoitoAnosAmanha() {
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", "12345678901", dataComIdade(18, 1));
        assertEquals("Data de Nascimento inválida: cliente deve ter pelo menos 18 anos!", e.getMessage());
        assertNull(dao.cadastrado);
    }

    @Test
    @DisplayName("Data de nascimento em branco é recusada")
    void recusaDataEmBranco() {
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", "12345678901", "");
        assertEquals("Data de Nascimento inválida: não pode ficar em branco!", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1995-03-14", "14-03-1995", "abc", "14/3/95"})
    @DisplayName("Data fora do formato DD/MM/YYYY é recusada")
    void recusaDataComFormatoErrado(String data) {
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", "12345678901", data);
        assertEquals("Data de Nascimento inválida: use o formato DD/MM/YYYY!", e.getMessage());
    }

    // Regressão do bug achado pelos testes: 31/02/2000 era aceito e salvo como 29/02/2000
    @ParameterizedTest
    @ValueSource(strings = {"31/02/2000", "31/04/1990", "29/02/2001"})
    @DisplayName("Regressão: data que não existe no calendário é recusada")
    void recusaDataInexistente(String data) {
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", "12345678901", data);
        assertEquals("Data de Nascimento inválida: use o formato DD/MM/YYYY!", e.getMessage());
        assertNull(dao.cadastrado);
    }

    // ---------- cadastrar: erros vindos do banco ----------
    @Test
    @DisplayName("CPF duplicado no banco (UNIQUE) vira mensagem amigável")
    void traduzCpfDuplicado() {
        dao.erroAoCadastrar = new SQLException("duplicate key", SqlState.UNIQUE_VIOLATION);
        IllegalArgumentException e = cadastrarEEsperarErro("Ana", "12345678901", "14/03/1995");
        assertEquals("Já existe um cliente cadastrado com este CPF.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro do banco passa adiante sem ser disfarçado")
    void repassaOutroErroDoBanco() {
        dao.erroAoCadastrar = new SQLException("banco fora do ar", "08001");
        SQLException e = assertThrows(SQLException.class,
                () -> controller.cadastrar("Ana", "12345678901", null, null, "14/03/1995"));
        assertEquals("08001", e.getSQLState());
    }

    // ---------- atualizar ----------
    @Test
    @DisplayName("Atualiza nome, telefone e e-mail do cliente")
    void atualizaCliente() throws SQLException {
        controller.atualizar(7, "Ana Maria", "51 98888-0000", "novo@email.com");

        assertEquals(7, dao.atualizado.getCodigo());
        assertEquals("Ana Maria", dao.atualizado.getNome());
        assertEquals("51 98888-0000", dao.atualizado.getTelefone());
        assertEquals("novo@email.com", dao.atualizado.getEmail());
    }

    @Test
    @DisplayName("Atualizar com nome em branco é recusado")
    void atualizarRecusaNomeEmBranco() {
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(7, " ", "1", "a@b.com"));
        assertNull(dao.atualizado);
    }

    @Test
    @DisplayName("Atualizar cliente que não existe avisa o código")
    void atualizarClienteInexistente() {
        dao.atualizarRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(99, "Ana", "1", "a@b.com"));
        assertEquals("Nenhum cliente encontrado com o Código 99.", e.getMessage());
    }

    // ---------- remover ----------
    @Test
    @DisplayName("Remove cliente existente")
    void removeCliente() throws SQLException {
        controller.remover(3);
        assertEquals(3, dao.removido);
    }

    @Test
    @DisplayName("Remover cliente que não existe avisa o código")
    void removerClienteInexistente() {
        dao.removerRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(99));
        assertEquals("Nenhum cliente encontrado com o Código 99.", e.getMessage());
    }

    // ---------- listar e buscar ----------
    @Test
    @DisplayName("Listar e buscar devolvem o que o DAO devolve")
    void listaEBusca() throws SQLException {
        Cliente ana = new Cliente();
        ana.setNome("Ana");
        dao.lista.add(ana);

        assertSame(dao.lista, controller.listar());
        assertSame(dao.lista, controller.buscarPorNome("an"));
        assertEquals("an", dao.termoBuscado);
    }
}
