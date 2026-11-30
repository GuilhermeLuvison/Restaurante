package dao;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import database.SqlState;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import models.Pedido;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PedidoDaoJdbcTest extends BancoTesteBase {

    private final PedidoDaoJdbc dao = new PedidoDaoJdbc();

    private static Pedido pedido(int codigoCliente, Integer codigoReserva, int mesa, String status) {
        return new Pedido(codigoCliente, null, codigoReserva, mesa, 2, null, status);
    }

    private int criarPedido(int cliente, Integer reserva, int mesa, String status) throws SQLException {
        dao.cadastrar(pedido(cliente, reserva, mesa, status));
        List<Pedido> doCliente = dao.buscarPorCodigoCliente(cliente);
        return doCliente.get(doCliente.size() - 1).getCodigo();
    }

    @Test
    @DisplayName("Grava e lê de volta o pedido, com o nome do cliente vindo do JOIN")
    void gravaELeDeVolta() throws SQLException {
        int cliente = criarCliente("Ana Souza");

        dao.cadastrar(pedido(cliente, null, 4, "Em preparo"));

        List<Pedido> pedidos = dao.listar();
        assertEquals(1, pedidos.size());
        Pedido lido = pedidos.get(0);
        assertEquals(cliente, lido.getCodigoCliente());
        assertEquals("Ana Souza", lido.getNomeCliente());
        assertNull(lido.getCodigoReserva());
        assertEquals(4, lido.getMesa());
        assertEquals(2, lido.getQuantidadePessoas());
        assertEquals("Em preparo", lido.getStatus());
        assertFalse(lido.getMomentoPedido().isBlank(), "o banco preenche o momento do pedido");
    }

    // ---------- pedido e a tabela mesas ----------
    @Test
    @DisplayName("Pedido sem reserva deixa a mesa Ocupada hoje")
    void pedidoOcupaAMesa() throws SQLException {
        dao.cadastrar(pedido(criarCliente("Ana"), null, 4, "Em preparo"));
        assertEquals("Ocupada", statusDaMesa(4, hoje()));
    }

    @Test
    @DisplayName("Segundo pedido na mesma mesa no mesmo dia é recusado (MESA1) e nada é gravado")
    void mesaOcupadaERecusada() throws SQLException {
        int ana = criarCliente("Ana");
        int bruno = criarCliente("Bruno");
        dao.cadastrar(pedido(ana, null, 4, "Em preparo"));

        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(pedido(bruno, null, 4, "Em preparo")));

        assertEquals(SqlState.MESA_INDISPONIVEL, e.getSQLState());
        assertEquals(1, dao.listar().size(), "a transação deve ter desfeito o INSERT do segundo pedido");
    }

    @Test
    @DisplayName("Pedidos em mesas diferentes convivem")
    void mesasDiferentesConvivem() throws SQLException {
        int ana = criarCliente("Ana");
        dao.cadastrar(pedido(ana, null, 1, "Em preparo"));
        dao.cadastrar(pedido(ana, null, 2, "Em preparo"));
        assertEquals(2, dao.listar().size());
    }

    @Test
    @DisplayName("Pedido ligado à reserva pode usar a mesa que ela reservou, e a mesa passa a Ocupada")
    void pedidoDaReservaUsaAMesaReservada() throws SQLException {
        LocalDate dia = hoje();
        int ana = criarCliente("Ana");
        int reserva = criarReserva(ana, 7, dia, "Confirmada");
        assertEquals("Reservada", statusDaMesa(7, dia));

        dao.cadastrar(pedido(ana, reserva, 7, "Em preparo"));

        assertEquals("Ocupada", statusDaMesa(7, dia));
        assertEquals(1, dao.buscarPorCodigoReserva(reserva).size());
    }

    @Test
    @DisplayName("Pedido SEM a reserva não pode usar uma mesa reservada (MESA1)")
    void pedidoSemReservaNaMesaReservadaERecusado() throws SQLException {
        LocalDate dia = hoje();
        int ana = criarCliente("Ana");
        int bruno = criarCliente("Bruno");
        criarReserva(ana, 7, dia, "Confirmada");

        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(pedido(bruno, null, 7, "Em preparo")));

        assertEquals(SqlState.MESA_INDISPONIVEL, e.getSQLState());
        assertEquals("Reservada", statusDaMesa(7, dia));
        assertTrue(dao.listar().isEmpty());
    }

    @Test
    @DisplayName("Pedido Cancelado não ocupa a mesa")
    void pedidoCanceladoNaoOcupaMesa() throws SQLException {
        dao.cadastrar(pedido(criarCliente("Ana"), null, 4, "Cancelado"));
        assertNull(statusDaMesa(4, hoje()));
    }

    @Test
    @DisplayName("Atualizar para Cancelado libera a mesa")
    void cancelarLiberaAMesa() throws SQLException {
        int ana = criarCliente("Ana");
        int codigo = criarPedido(ana, null, 4, "Em preparo");

        Pedido cancelado = pedido(ana, null, 4, "Cancelado");
        cancelado.setCodigo(codigo);
        assertTrue(dao.atualizar(cancelado));

        assertEquals("Disponível", statusDaMesa(4, hoje()));
        assertEquals("Cancelado", dao.listar().get(0).getStatus());
    }

    @Test
    @DisplayName("Trocar a mesa do pedido libera a antiga e ocupa a nova")
    void trocarDeMesa() throws SQLException {
        int ana = criarCliente("Ana");
        int codigo = criarPedido(ana, null, 4, "Em preparo");

        Pedido alterado = pedido(ana, null, 9, "Em preparo");
        alterado.setCodigo(codigo);
        alterado.setQuantidadePessoas(5);
        assertTrue(dao.atualizar(alterado));

        assertEquals("Disponível", statusDaMesa(4, hoje()));
        assertEquals("Ocupada", statusDaMesa(9, hoje()));
        Pedido lido = dao.listar().get(0);
        assertEquals(9, lido.getMesa());
        assertEquals(5, lido.getQuantidadePessoas());
    }

    @Test
    @DisplayName("Trocar para uma mesa ocupada por outro falha e o pedido fica como estava")
    void trocarParaMesaOcupadaFazRollback() throws SQLException {
        int ana = criarCliente("Ana");
        int bruno = criarCliente("Bruno");
        int codigoAna = criarPedido(ana, null, 4, "Em preparo");
        criarPedido(bruno, null, 9, "Em preparo");

        Pedido alterado = pedido(ana, null, 9, "Em preparo");
        alterado.setCodigo(codigoAna);

        SQLException e = assertThrows(SQLException.class, () -> dao.atualizar(alterado));

        assertEquals(SqlState.MESA_INDISPONIVEL, e.getSQLState());
        assertEquals(4, dao.buscarPorCodigoCliente(ana).get(0).getMesa());
        assertEquals("Ocupada", statusDaMesa(4, hoje()), "a mesa original continua ocupada pelo pedido");
    }

    @Test
    @DisplayName("Atualizar pedido que não existe devolve false")
    void atualizarInexistente() throws SQLException {
        Pedido fantasma = pedido(1, null, 4, "Em preparo");
        fantasma.setCodigo(9999);
        assertFalse(dao.atualizar(fantasma));
    }

    @Test
    @DisplayName("Remover pedido sem reserva devolve a mesa para Disponível")
    void removerLiberaAMesa() throws SQLException {
        int codigo = criarPedido(criarCliente("Ana"), null, 4, "Em preparo");

        assertTrue(dao.remover(codigo));

        assertTrue(dao.listar().isEmpty());
        assertEquals("Disponível", statusDaMesa(4, hoje()));
        assertFalse(dao.remover(codigo));
    }

    @Test
    @DisplayName("Remover pedido que veio de reserva devolve a mesa para Reservada")
    void removerPedidoDeReservaVoltaParaReservada() throws SQLException {
        LocalDate dia = hoje();
        int ana = criarCliente("Ana");
        int reserva = criarReserva(ana, 7, dia, "Confirmada");
        int codigo = criarPedido(ana, reserva, 7, "Em preparo");

        assertTrue(dao.remover(codigo));

        assertEquals("Reservada", statusDaMesa(7, dia));
    }

    // ---------- buscas ----------
    @Test
    @DisplayName("Buscas por nome do cliente, por código do cliente e por reserva")
    void buscas() throws SQLException {
        LocalDate dia = hoje();
        int ana = criarCliente("Ana Souza");
        int bruno = criarCliente("Bruno Alves");
        int reserva = criarReserva(ana, 7, dia, "Confirmada");
        criarPedido(ana, reserva, 7, "Em preparo");
        criarPedido(ana, null, 1, "Entregue");
        criarPedido(bruno, null, 2, "Em preparo");

        assertEquals(2, dao.buscarPorNomeCliente("souza").size());
        assertEquals(1, dao.buscarPorNomeCliente("BRUNO").size());
        assertTrue(dao.buscarPorNomeCliente("xyz").isEmpty());
        assertEquals(2, dao.buscarPorCodigoCliente(ana).size());
        assertEquals(1, dao.buscarPorCodigoReserva(reserva).size());
        assertTrue(dao.buscarPorCodigoReserva(9999).isEmpty());
    }

    // ---------- regras do banco ----------
    @Test
    @DisplayName("Cliente que não existe é recusado pelo banco (FK, SQLState 23503)")
    void clienteInexistente() {
        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(pedido(9999, null, 4, "Em preparo")));
        assertEquals(SqlState.FK_VIOLATION, e.getSQLState());
    }

    @Test
    @DisplayName("Status fora da lista é recusado pelo banco (CHECK, SQLState 23514)")
    void statusInvalido() throws SQLException {
        int cliente = criarCliente("Ana");
        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(pedido(cliente, null, 4, "Pendente")));
        assertEquals("23514", e.getSQLState());
    }
}
