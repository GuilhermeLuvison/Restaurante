package controllers;

import static org.junit.jupiter.api.Assertions.*;

import dao.MesaDao;
import database.SqlState;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import models.Mesa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MesaControllerTest {

    static class MesaDaoFalso implements MesaDao {

        Mesa cadastrada;
        Mesa atualizada;
        Integer removida;
        Mesa mesaExistente; // o que buscarPorCodigo devolve (null = não existe)
        SQLException erroAoCadastrar;
        SQLException erroAoAtualizar;
        boolean atualizarRetorna = true;
        boolean removerRetorna = true;
        String chamada; // qual busca foi usada: listar, data, numero ou status
        Object parametroDaBusca;
        List<Mesa> lista = new ArrayList<>();

        @Override
        public void cadastrar(Mesa mesa) throws SQLException {
            if (erroAoCadastrar != null) {
                throw erroAoCadastrar;
            }
            cadastrada = mesa;
        }

        @Override
        public List<Mesa> listar() {
            chamada = "listar";
            return lista;
        }

        @Override
        public Mesa buscarPorCodigo(int codigo) {
            return mesaExistente;
        }

        @Override
        public List<Mesa> buscarPorData(String termo) {
            chamada = "data";
            parametroDaBusca = termo;
            return lista;
        }

        @Override
        public List<Mesa> buscarPorNumero(int numero) {
            chamada = "numero";
            parametroDaBusca = numero;
            return lista;
        }

        @Override
        public List<Mesa> buscarPorStatus(String termo) {
            chamada = "status";
            parametroDaBusca = termo;
            return lista;
        }

        @Override
        public boolean atualizar(Mesa mesa) throws SQLException {
            if (erroAoAtualizar != null) {
                throw erroAoAtualizar;
            }
            atualizada = mesa;
            return atualizarRetorna;
        }

        @Override
        public boolean remover(int codigo) {
            removida = codigo;
            return removerRetorna;
        }
    }

    private MesaDaoFalso dao;
    private MesaController controller;

    @BeforeEach
    void montarCenario() {
        dao = new MesaDaoFalso();
        controller = new MesaController(dao);
    }

    private static Mesa mesaComStatus(String status) {
        Mesa mesa = new Mesa(4, "02/10/2026");
        mesa.setStatus(status);
        return mesa;
    }

    // ---------- cadastrar ----------
    @Test
    @DisplayName("Cadastra mesa válida")
    void cadastraMesaValida() throws SQLException {
        controller.cadastrar(4, "02/10/2026");

        assertEquals(4, dao.cadastrada.getNumero());
        assertEquals("02/10/2026", dao.cadastrada.getDataMesa());
    }

    @Test
    @DisplayName("Mesa 0 (borda) é recusada")
    void recusaMesaZero() {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(0, "02/10/2026"));
        assertNull(dao.cadastrada);
    }

    @Test
    @DisplayName("Data em branco é recusada")
    void recusaDataEmBranco() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(4, " "));
        assertEquals("Data da Mesa inválida: não pode ficar em branco!", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-10-02", "abc", "31/02/2026", "31/04/2026"})
    @DisplayName("Data fora do formato ou que não existe no calendário é recusada")
    void recusaDataInvalida(String data) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(4, data));
        assertEquals("Data da Mesa inválida: use o formato DD/MM/YYYY!", e.getMessage());
        assertNull(dao.cadastrada);
    }

    @Test
    @DisplayName("Mesa repetida na mesma data (UNIQUE) vira mensagem amigável")
    void traduzMesaDuplicada() {
        dao.erroAoCadastrar = new SQLException("duplicate key", SqlState.UNIQUE_VIOLATION);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(4, "02/10/2026"));
        assertEquals("A mesa 4 já está registrada em 02/10/2026.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro do banco passa adiante")
    void repassaOutroErro() {
        dao.erroAoCadastrar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.cadastrar(4, "02/10/2026"));
    }

    // ---------- buscar: a busca única escolhe o critério pelo formato do termo ----------
    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("Busca em branco lista tudo")
    void buscaEmBrancoListaTudo(String termo) throws SQLException {
        controller.buscar(termo);
        assertEquals("listar", dao.chamada);
    }

    @Test
    @DisplayName("Busca null lista tudo")
    void buscaNullListaTudo() throws SQLException {
        controller.buscar(null);
        assertEquals("listar", dao.chamada);
    }

    @ParameterizedTest
    @ValueSource(strings = {"02/10/2026", "10/2026", "02/10"})
    @DisplayName("Termo com barra busca por data (completa ou parcial)")
    void termoComBarraBuscaPorData(String termo) throws SQLException {
        controller.buscar(termo);
        assertEquals("data", dao.chamada);
        assertEquals(termo, dao.parametroDaBusca);
    }

    @Test
    @DisplayName("Termo só com dígitos busca por número da mesa")
    void termoNumericoBuscaPorNumero() throws SQLException {
        controller.buscar(" 7 ");
        assertEquals("numero", dao.chamada);
        assertEquals(7, dao.parametroDaBusca);
    }

    @Test
    @DisplayName("Número grande demais para int é recusado com mensagem clara")
    void numeroGrandeDemaisERecusado() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.buscar("99999999999"));
        assertEquals("Número de mesa inválido.", e.getMessage());
    }

    @Test
    @DisplayName("Qualquer outro termo busca por status")
    void outroTermoBuscaPorStatus() throws SQLException {
        controller.buscar("Ocupada");
        assertEquals("status", dao.chamada);
        assertEquals("Ocupada", dao.parametroDaBusca);
    }

    // ---------- atualizar: só mesa Disponível pode ser alterada ----------
    @Test
    @DisplayName("Atualiza número e data de uma mesa Disponível")
    void atualizaMesaDisponivel() throws SQLException {
        dao.mesaExistente = mesaComStatus("Disponível");

        controller.atualizar(1, 9, "05/10/2026");

        assertEquals(1, dao.atualizada.getCodigo());
        assertEquals(9, dao.atualizada.getNumero());
        assertEquals("05/10/2026", dao.atualizada.getDataMesa());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ocupada", "Reservada"})
    @DisplayName("Mesa Ocupada ou Reservada não pode ser alterada por aqui")
    void naoAtualizaMesaOcupadaOuReservada(String status) {
        dao.mesaExistente = mesaComStatus(status);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(1, 9, "05/10/2026"));

        assertTrue(e.getMessage().contains("está " + status));
        assertTrue(e.getMessage().contains("não pode ser alterada"));
        assertNull(dao.atualizada);
    }

    @Test
    @DisplayName("Atualizar mesa que não existe avisa o código")
    void atualizarMesaInexistente() {
        dao.mesaExistente = null;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(99, 9, "05/10/2026"));
        assertEquals("Nenhuma mesa encontrada com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("Atualizar com mesa 0 ou data ruim é recusado antes de consultar o banco")
    void atualizarRecusaDadosInvalidos() {
        dao.mesaExistente = mesaComStatus("Disponível");
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(1, 0, "05/10/2026"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(1, 9, "31/02/2026"));
        assertNull(dao.atualizada);
    }

    @Test
    @DisplayName("DAO que não atualiza nenhuma linha vira mensagem com o código")
    void atualizarDaoSemLinhas() {
        dao.mesaExistente = mesaComStatus("Disponível");
        dao.atualizarRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(1, 9, "05/10/2026"));
        assertEquals("Nenhuma mesa disponível encontrada com o Código 1.", e.getMessage());
    }

    @Test
    @DisplayName("Mudar para número e data que já existem (UNIQUE) vira mensagem amigável")
    void atualizarTraduzMesaDuplicada() {
        dao.mesaExistente = mesaComStatus("Disponível");
        dao.erroAoAtualizar = new SQLException("duplicate key", SqlState.UNIQUE_VIOLATION);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(1, 9, "05/10/2026"));
        assertEquals("A mesa 9 já está registrada em 05/10/2026.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro ao atualizar passa adiante")
    void atualizarRepassaOutroErro() {
        dao.mesaExistente = mesaComStatus("Disponível");
        dao.erroAoAtualizar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.atualizar(1, 9, "05/10/2026"));
    }

    // ---------- remover: só mesa Disponível pode ser removida ----------
    @Test
    @DisplayName("Remove uma mesa Disponível")
    void removeMesaDisponivel() throws SQLException {
        dao.mesaExistente = mesaComStatus("Disponível");
        controller.remover(1);
        assertEquals(1, dao.removida);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ocupada", "Reservada"})
    @DisplayName("Mesa Ocupada ou Reservada não pode ser removida por aqui")
    void naoRemoveMesaOcupadaOuReservada(String status) {
        dao.mesaExistente = mesaComStatus(status);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(1));

        assertTrue(e.getMessage().contains("não pode ser removida"));
        assertNull(dao.removida);
    }

    @Test
    @DisplayName("Remover mesa que não existe avisa o código")
    void removerMesaInexistente() {
        dao.mesaExistente = null;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(99));
        assertEquals("Nenhuma mesa encontrada com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("DAO que não remove nenhuma linha vira mensagem com o código")
    void removerDaoSemLinhas() {
        dao.mesaExistente = mesaComStatus("Disponível");
        dao.removerRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(1));
        assertEquals("Nenhuma mesa disponível encontrada com o Código 1.", e.getMessage());
    }

    @Test
    @DisplayName("Listar devolve o que o DAO devolve")
    void listar() throws SQLException {
        assertSame(dao.lista, controller.listar());
    }
}
