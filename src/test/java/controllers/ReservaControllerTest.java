package controllers;

import static org.junit.jupiter.api.Assertions.*;

import dao.ReservaDao;
import database.SqlState;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import models.Reserva;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReservaControllerTest {

    static class ReservaDaoFalso implements ReservaDao {

        Reserva cadastrada;
        Reserva atualizada;
        Integer removida;
        Integer codigoClienteBuscado;
        String termoBuscado;
        SQLException erroAoCadastrar;
        SQLException erroAoAtualizar;
        boolean atualizarRetorna = true;
        boolean removerRetorna = true;
        List<Reserva> lista = new ArrayList<>();

        @Override
        public void cadastrar(Reserva reserva) throws SQLException {
            if (erroAoCadastrar != null) {
                throw erroAoCadastrar;
            }
            cadastrada = reserva;
        }

        @Override
        public List<Reserva> listar() {
            return lista;
        }

        @Override
        public List<Reserva> buscarPorNomeCliente(String termo) {
            termoBuscado = termo;
            return lista;
        }

        @Override
        public List<Reserva> buscarPorCodigoCliente(int codigoCliente) {
            codigoClienteBuscado = codigoCliente;
            return lista;
        }

        @Override
        public boolean atualizar(Reserva reserva) throws SQLException {
            if (erroAoAtualizar != null) {
                throw erroAoAtualizar;
            }
            atualizada = reserva;
            return atualizarRetorna;
        }

        @Override
        public boolean remover(int codigo) {
            removida = codigo;
            return removerRetorna;
        }
    }

    private ReservaDaoFalso dao;
    private ReservaController controller;

    @BeforeEach
    void montarCenario() {
        dao = new ReservaDaoFalso();
        controller = new ReservaController(dao);
    }

    // ---------- cadastrar: caminho feliz ----------
    @Test
    @DisplayName("Cadastra reserva válida e entrega todos os campos ao DAO")
    void cadastraReservaValida() throws SQLException {
        controller.cadastrar(1, 4, 2, "Perto da janela", "02/10/2026", "Confirmada");

        assertEquals(1, dao.cadastrada.getCodigoCliente());
        assertEquals(4, dao.cadastrada.getMesa());
        assertEquals(2, dao.cadastrada.getQuantidadePessoas());
        assertEquals("Perto da janela", dao.cadastrada.getObservacao());
        assertEquals("02/10/2026", dao.cadastrada.getDataReserva());
        assertEquals("Confirmada", dao.cadastrada.getStatus());
    }

    @Test
    @DisplayName("Observação é opcional (null é aceito)")
    void observacaoNullEAceita() throws SQLException {
        controller.cadastrar(1, 4, 2, null, "02/10/2026", "Pendente");
        assertNull(dao.cadastrada.getObservacao());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Confirmada", "Pendente", "Cancelada"})
    @DisplayName("Os três status do banco são aceitos")
    void aceitaOsTresStatus(String status) throws SQLException {
        controller.cadastrar(1, 4, 2, null, "02/10/2026", status);
        assertEquals(status, dao.cadastrada.getStatus());
    }

    // ---------- cadastrar: bordas e entradas inválidas ----------
    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("Cliente 0 (borda) ou negativo é recusado")
    void recusaClienteInvalido(int codigoCliente) {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(codigoCliente, 4, 2, null, "02/10/2026", "Pendente"));
        assertNull(dao.cadastrada);
    }

    @Test
    @DisplayName("Mesa 0 e quantidade 0 (bordas) são recusadas")
    void recusaMesaEQuantidadeZero() {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, 0, 2, null, "02/10/2026", "Pendente"));
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, 4, 0, null, "02/10/2026", "Pendente"));
        assertNull(dao.cadastrada);
    }

    @Test
    @DisplayName("Data em branco é recusada")
    void recusaDataEmBranco() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(1, 4, 2, null, " ", "Pendente"));
        assertEquals("Data de Reserva inválida: não pode ficar em branco!", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-10-02", "02-10-2026", "abc"})
    @DisplayName("Data fora do formato DD/MM/YYYY é recusada")
    void recusaDataComFormatoErrado(String data) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(1, 4, 2, null, data, "Pendente"));
        assertEquals("Data de Reserva inválida: use o formato DD/MM/YYYY!", e.getMessage());
    }

    // Regressão do bug achado pelos testes: 31/04/2026 virava 30/04/2026 sem aviso
    @ParameterizedTest
    @ValueSource(strings = {"31/02/2026", "31/04/2026", "30/02/2026"})
    @DisplayName("Regressão: data que não existe no calendário é recusada")
    void recusaDataInexistente(String data) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(1, 4, 2, null, data, "Pendente"));
        assertEquals("Data de Reserva inválida: use o formato DD/MM/YYYY!", e.getMessage());
        assertNull(dao.cadastrada);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Aprovada", "confirmada"})
    @DisplayName("Status vazio ou fora da lista é recusado")
    void recusaStatusInvalido(String status) {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, 4, 2, null, "02/10/2026", status));
        assertNull(dao.cadastrada);
    }

    // ---------- cadastrar: erros vindos do banco ----------
    @Test
    @DisplayName("Cliente que não existe (FK) vira mensagem amigável")
    void traduzViolacaoDeChaveEstrangeira() {
        dao.erroAoCadastrar = new SQLException("fk", SqlState.FK_VIOLATION);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(99, 4, 2, null, "02/10/2026", "Pendente"));
        assertEquals("Cliente não encontrado. Selecione um cliente válido.", e.getMessage());
    }

    @Test
    @DisplayName("Mesa já reservada ou ocupada vira mensagem amigável")
    void traduzMesaIndisponivel() {
        dao.erroAoCadastrar = new SQLException("A mesa 4 já está reservada ou ocupada em 02/10/2026.", SqlState.MESA_INDISPONIVEL);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(1, 4, 2, null, "02/10/2026", "Pendente"));
        assertEquals("A mesa 4 já está reservada ou ocupada em 02/10/2026.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro do banco passa adiante")
    void repassaOutroErro() {
        dao.erroAoCadastrar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.cadastrar(1, 4, 2, null, "02/10/2026", "Pendente"));
    }

    // ---------- atualizar ----------
    @Test
    @DisplayName("Atualiza quantidade, observação, data e status")
    void atualizaReserva() throws SQLException {
        controller.atualizar(3, 5, "Sem glúten", "10/10/2026", "Confirmada");

        assertEquals(3, dao.atualizada.getCodigo());
        assertEquals(5, dao.atualizada.getQuantidadePessoas());
        assertEquals("Sem glúten", dao.atualizada.getObservacao());
        assertEquals("10/10/2026", dao.atualizada.getDataReserva());
        assertEquals("Confirmada", dao.atualizada.getStatus());
    }

    @Test
    @DisplayName("Atualizar com quantidade 0, data ruim ou status ruim é recusado")
    void atualizarRecusaDadosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(3, 0, null, "10/10/2026", "Pendente"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(3, 2, null, "31/02/2026", "Pendente"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(3, 2, null, "10/10/2026", "Outro"));
        assertNull(dao.atualizada);
    }

    @Test
    @DisplayName("Atualizar reserva que não existe avisa o código")
    void atualizarReservaInexistente() {
        dao.atualizarRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.atualizar(99, 2, null, "10/10/2026", "Pendente"));
        assertEquals("Nenhuma reserva encontrada com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("Atualizar data para um dia com a mesa ocupada vira mensagem amigável")
    void atualizarMesaIndisponivel() {
        dao.erroAoAtualizar = new SQLException("A mesa 4 já está reservada ou ocupada em 10/10/2026.", SqlState.MESA_INDISPONIVEL);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.atualizar(3, 2, null, "10/10/2026", "Pendente"));
        assertEquals("A mesa 4 já está reservada ou ocupada em 10/10/2026.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro ao atualizar passa adiante")
    void atualizarRepassaOutroErro() {
        dao.erroAoAtualizar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.atualizar(3, 2, null, "10/10/2026", "Pendente"));
    }

    // ---------- remover, listar e buscar ----------
    @Test
    @DisplayName("Remove reserva existente")
    void removeReserva() throws SQLException {
        controller.remover(2);
        assertEquals(2, dao.removida);
    }

    @Test
    @DisplayName("Remover reserva que não existe avisa o código")
    void removerReservaInexistente() {
        dao.removerRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(99));
        assertEquals("Nenhuma reserva encontrada com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("Listar e as buscas repassam os parâmetros ao DAO")
    void listaEBuscas() throws SQLException {
        assertSame(dao.lista, controller.listar());
        assertSame(dao.lista, controller.buscarPorNomeCliente("ana"));
        assertSame(dao.lista, controller.buscarPorCodigoCliente(3));
        assertEquals("ana", dao.termoBuscado);
        assertEquals(3, dao.codigoClienteBuscado);
    }
}
