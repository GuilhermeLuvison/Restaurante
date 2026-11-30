package controllers;

import static org.junit.jupiter.api.Assertions.*;

import dao.PedidoDao;
import database.SqlState;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import models.Pedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PedidoControllerTest {

    static class PedidoDaoFalso implements PedidoDao {

        Pedido cadastrado;
        Pedido atualizado;
        Integer removido;
        Integer codigoClienteBuscado;
        Integer codigoReservaBuscado;
        String termoBuscado;
        SQLException erroAoCadastrar;
        SQLException erroAoAtualizar;
        boolean atualizarRetorna = true;
        boolean removerRetorna = true;
        List<Pedido> lista = new ArrayList<>();

        @Override
        public void cadastrar(Pedido pedido) throws SQLException {
            if (erroAoCadastrar != null) {
                throw erroAoCadastrar;
            }
            cadastrado = pedido;
        }

        @Override
        public List<Pedido> listar() {
            return lista;
        }

        @Override
        public List<Pedido> buscarPorNomeCliente(String termo) {
            termoBuscado = termo;
            return lista;
        }

        @Override
        public List<Pedido> buscarPorCodigoCliente(int codigoCliente) {
            codigoClienteBuscado = codigoCliente;
            return lista;
        }

        @Override
        public List<Pedido> buscarPorCodigoReserva(int codigoReserva) {
            codigoReservaBuscado = codigoReserva;
            return lista;
        }

        @Override
        public boolean atualizar(Pedido pedido) throws SQLException {
            if (erroAoAtualizar != null) {
                throw erroAoAtualizar;
            }
            atualizado = pedido;
            return atualizarRetorna;
        }

        @Override
        public boolean remover(int codigo) {
            removido = codigo;
            return removerRetorna;
        }
    }

    private PedidoDaoFalso dao;
    private PedidoController controller;

    @BeforeEach
    void montarCenario() {
        dao = new PedidoDaoFalso();
        controller = new PedidoController(dao);
    }

    // ---------- cadastrar: caminho feliz ----------
    @Test
    @DisplayName("Cadastra pedido sem reserva (reserva é opcional)")
    void cadastraPedidoSemReserva() throws SQLException {
        controller.cadastrar(1, null, 4, 2, "Em preparo");

        assertEquals(1, dao.cadastrado.getCodigoCliente());
        assertNull(dao.cadastrado.getCodigoReserva());
        assertEquals(4, dao.cadastrado.getMesa());
        assertEquals(2, dao.cadastrado.getQuantidadePessoas());
        assertEquals("Em preparo", dao.cadastrado.getStatus());
    }

    @Test
    @DisplayName("Cadastra pedido vinculado a uma reserva")
    void cadastraPedidoComReserva() throws SQLException {
        controller.cadastrar(1, 5, 4, 2, "Entregue");
        assertEquals(5, dao.cadastrado.getCodigoReserva());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Entregue", "Em preparo", "Cancelado"})
    @DisplayName("Os três status do banco são aceitos")
    void aceitaOsTresStatus(String status) throws SQLException {
        controller.cadastrar(1, null, 1, 1, status);
        assertEquals(status, dao.cadastrado.getStatus());
    }

    // ---------- cadastrar: entradas inválidas e bordas ----------
    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("Cliente 0 (borda) ou negativo é recusado")
    void recusaClienteInvalido(int codigoCliente) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(codigoCliente, null, 1, 1, "Entregue"));
        assertEquals("Selecione um cliente válido.", e.getMessage());
        assertNull(dao.cadastrado);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("Reserva informada com 0 (borda) ou negativa é recusada")
    void recusaReservaInvalida(int codigoReserva) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.cadastrar(1, codigoReserva, 1, 1, "Entregue"));
        assertEquals("Reserva inválida.", e.getMessage());
    }

    @Test
    @DisplayName("Mesa 0 (borda) é recusada")
    void recusaMesaZero() {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, null, 0, 1, "Entregue"));
        assertNull(dao.cadastrado);
    }

    @Test
    @DisplayName("Quantidade de pessoas 0 (borda) é recusada")
    void recusaQuantidadeZero() {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, null, 1, 0, "Entregue"));
        assertNull(dao.cadastrado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "Pendente", "entregue"})
    @DisplayName("Status vazio ou fora da lista é recusado (a comparação diferencia maiúsculas)")
    void recusaStatusInvalido(String status) {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, null, 1, 1, status));
        assertNull(dao.cadastrado);
    }

    @Test
    @DisplayName("Status null é recusado")
    void recusaStatusNull() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, null, 1, 1, null));
        assertEquals("Status inválido: não pode ficar em branco!", e.getMessage());
    }

    // ---------- cadastrar: erros vindos do banco ----------
    @Test
    @DisplayName("Cliente ou reserva que não existem (FK) viram mensagem amigável")
    void traduzViolacaoDeChaveEstrangeira() {
        dao.erroAoCadastrar = new SQLException("fk", SqlState.FK_VIOLATION);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, null, 1, 1, "Entregue"));
        assertEquals("Cliente ou Reservas não encontrados. Verifique os dados selecionados.", e.getMessage());
    }

    @Test
    @DisplayName("Mesa ocupada em pedido SEM reserva: mensagem do banco + dica para vincular a reserva")
    void mesaIndisponivelSemReservaTemDica() {
        dao.erroAoCadastrar = new SQLException("A mesa 4 já está reservada ou ocupada.", SqlState.MESA_INDISPONIVEL);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, null, 4, 1, "Entregue"));
        assertTrue(e.getMessage().startsWith("A mesa 4 já está reservada ou ocupada."));
        assertTrue(e.getMessage().contains("selecione-a no pedido"));
    }

    @Test
    @DisplayName("Mesa ocupada em pedido COM reserva: só a mensagem do banco, sem a dica")
    void mesaIndisponivelComReservaNaoTemDica() {
        dao.erroAoCadastrar = new SQLException("A mesa 4 já está reservada ou ocupada.", SqlState.MESA_INDISPONIVEL);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, 9, 4, 1, "Entregue"));
        assertEquals("A mesa 4 já está reservada ou ocupada.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro do banco passa adiante")
    void repassaOutroErro() {
        dao.erroAoCadastrar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.cadastrar(1, null, 1, 1, "Entregue"));
    }

    // ---------- atualizar ----------
    @Test
    @DisplayName("Atualiza mesa, quantidade de pessoas e status")
    void atualizaPedido() throws SQLException {
        controller.atualizar(8, 6, 3, "Cancelado");

        assertEquals(8, dao.atualizado.getCodigo());
        assertEquals(6, dao.atualizado.getMesa());
        assertEquals(3, dao.atualizado.getQuantidadePessoas());
        assertEquals("Cancelado", dao.atualizado.getStatus());
    }

    @Test
    @DisplayName("Atualizar com mesa 0, pessoas 0 ou status inválido é recusado")
    void atualizarRecusaDadosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(8, 0, 1, "Entregue"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(8, 1, 0, "Entregue"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(8, 1, 1, "Qualquer"));
        assertNull(dao.atualizado);
    }

    @Test
    @DisplayName("Atualizar pedido que não existe avisa o código")
    void atualizarPedidoInexistente() {
        dao.atualizarRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(99, 1, 1, "Entregue"));
        assertEquals("Nenhum pedido encontrado com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("Atualizar para uma mesa ocupada vira mensagem amigável")
    void atualizarMesaIndisponivel() {
        dao.erroAoAtualizar = new SQLException("A mesa 2 já está reservada ou ocupada.", SqlState.MESA_INDISPONIVEL);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(8, 2, 1, "Entregue"));
        assertEquals("A mesa 2 já está reservada ou ocupada.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro ao atualizar passa adiante")
    void atualizarRepassaOutroErro() {
        dao.erroAoAtualizar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.atualizar(8, 2, 1, "Entregue"));
    }

    // ---------- remover, listar e buscar ----------
    @Test
    @DisplayName("Remove pedido existente")
    void removePedido() throws SQLException {
        controller.remover(4);
        assertEquals(4, dao.removido);
    }

    @Test
    @DisplayName("Remover pedido que não existe avisa o código")
    void removerPedidoInexistente() {
        dao.removerRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(99));
        assertEquals("Nenhum pedido encontrado com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("Listar e as três buscas repassam os parâmetros ao DAO")
    void listaEBuscas() throws SQLException {
        assertSame(dao.lista, controller.listar());
        assertSame(dao.lista, controller.buscarPorNomeCliente("ana"));
        assertSame(dao.lista, controller.buscarPorCodigoCliente(3));
        assertSame(dao.lista, controller.buscarPorCodigoReserva(5));
        assertEquals("ana", dao.termoBuscado);
        assertEquals(3, dao.codigoClienteBuscado);
        assertEquals(5, dao.codigoReservaBuscado);
    }
}
