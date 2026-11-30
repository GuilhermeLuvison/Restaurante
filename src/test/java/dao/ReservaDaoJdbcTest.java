package dao;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import database.SqlState;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import models.Reserva;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReservaDaoJdbcTest extends BancoTesteBase {

    private final ReservaDaoJdbc dao = new ReservaDaoJdbc();

    private static Reserva reserva(int codigoCliente, int mesa, LocalDate data, String status) {
        Reserva reserva = new Reserva(null, mesa, 4, "Perto da janela", texto(data), status);
        reserva.setCodigoCliente(codigoCliente);
        return reserva;
    }

    @Test
    @DisplayName("Grava e lê de volta a reserva, com o nome do cliente vindo do JOIN")
    void gravaELeDeVolta() throws SQLException {
        int cliente = criarCliente("Ana Souza");
        LocalDate dia = hoje().plusDays(3);

        dao.cadastrar(reserva(cliente, 5, dia, "Confirmada"));

        List<Reserva> reservas = dao.listar();
        assertEquals(1, reservas.size());
        Reserva lida = reservas.get(0);
        assertEquals(cliente, lida.getCodigoCliente());
        assertEquals("Ana Souza", lida.getNomeCliente());
        assertEquals(5, lida.getMesa());
        assertEquals(4, lida.getQuantidadePessoas());
        assertEquals("Perto da janela", lida.getObservacao());
        assertEquals(texto(dia), lida.getDataReserva());
        assertEquals("Confirmada", lida.getStatus());
    }

    // ---------- reserva e a tabela mesas ----------
    @Test
    @DisplayName("Reservar marca a mesa como Reservada naquele dia")
    void reservarMarcaAMesa() throws SQLException {
        LocalDate dia = hoje().plusDays(1);
        dao.cadastrar(reserva(criarCliente("Ana"), 5, dia, "Pendente"));

        assertEquals("Reservada", statusDaMesa(5, dia));
    }

    @Test
    @DisplayName("A mesma mesa no mesmo dia para outra reserva é recusada (MESA1) e nada é gravado")
    void mesaJaReservadaERecusada() throws SQLException {
        LocalDate dia = hoje().plusDays(1);
        int ana = criarCliente("Ana");
        int bruno = criarCliente("Bruno");
        dao.cadastrar(reserva(ana, 5, dia, "Confirmada"));

        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(reserva(bruno, 5, dia, "Confirmada")));

        assertEquals(SqlState.MESA_INDISPONIVEL, e.getSQLState());
        assertEquals("A mesa 5 já está reservada ou ocupada em " + texto(dia) + ".", e.getMessage());
        assertEquals(1, dao.listar().size(), "a transação deve ter desfeito o INSERT da segunda reserva");
    }

    @Test
    @DisplayName("A mesma mesa em outro dia pode ser reservada")
    void mesmaMesaEmOutroDiaEPermitida() throws SQLException {
        int cliente = criarCliente("Ana");
        LocalDate dia = hoje().plusDays(1);

        dao.cadastrar(reserva(cliente, 5, dia, "Confirmada"));
        dao.cadastrar(reserva(cliente, 5, dia.plusDays(1), "Confirmada"));

        assertEquals(2, dao.listar().size());
    }

    @Test
    @DisplayName("Reserva Cancelada não ocupa a mesa, e não bloqueia a próxima reserva")
    void reservaCanceladaNaoOcupaMesa() throws SQLException {
        LocalDate dia = hoje().plusDays(1);
        int ana = criarCliente("Ana");
        int bruno = criarCliente("Bruno");

        dao.cadastrar(reserva(ana, 5, dia, "Cancelada"));
        assertNull(statusDaMesa(5, dia));

        dao.cadastrar(reserva(bruno, 5, dia, "Confirmada"));
        assertEquals("Reservada", statusDaMesa(5, dia));
    }

    @Test
    @DisplayName("Atualizar para Cancelada libera a mesa")
    void cancelarLiberaAMesa() throws SQLException {
        LocalDate dia = hoje().plusDays(1);
        int codigo = criarReserva(criarCliente("Ana"), 5, dia, "Confirmada");

        Reserva cancelada = reserva(0, 5, dia, "Cancelada");
        cancelada.setCodigo(codigo);
        assertTrue(dao.atualizar(cancelada));

        assertEquals("Disponível", statusDaMesa(5, dia));
        assertEquals("Cancelada", dao.listar().get(0).getStatus());
    }

    @Test
    @DisplayName("Mudar a data da reserva libera a mesa do dia antigo e reserva a do dia novo")
    void mudarDataMoveAReservaDeMesa() throws SQLException {
        LocalDate antiga = hoje().plusDays(1);
        LocalDate nova = hoje().plusDays(2);
        int codigo = criarReserva(criarCliente("Ana"), 5, antiga, "Confirmada");

        Reserva alterada = reserva(0, 5, nova, "Confirmada");
        alterada.setCodigo(codigo);
        alterada.setQuantidadePessoas(6);
        alterada.setObservacao("Aniversário");
        assertTrue(dao.atualizar(alterada));

        assertEquals("Disponível", statusDaMesa(5, antiga));
        assertEquals("Reservada", statusDaMesa(5, nova));
        Reserva lida = dao.listar().get(0);
        assertEquals(texto(nova), lida.getDataReserva());
        assertEquals(6, lida.getQuantidadePessoas());
        assertEquals("Aniversário", lida.getObservacao());
        assertEquals(5, lida.getMesa(), "a mesa da reserva não muda no atualizar");
    }

    @Test
    @DisplayName("Mudar a data para um dia em que a mesa está tomada falha e a reserva fica como estava")
    void mudarDataParaDiaOcupadoFazRollback() throws SQLException {
        LocalDate dia1 = hoje().plusDays(1);
        LocalDate dia2 = hoje().plusDays(2);
        int ana = criarCliente("Ana");
        int bruno = criarCliente("Bruno");
        int codigoAna = criarReserva(ana, 5, dia1, "Confirmada");
        criarReserva(bruno, 5, dia2, "Confirmada");

        Reserva alterada = reserva(0, 5, dia2, "Confirmada");
        alterada.setCodigo(codigoAna);

        SQLException e = assertThrows(SQLException.class, () -> dao.atualizar(alterada));

        assertEquals(SqlState.MESA_INDISPONIVEL, e.getSQLState());
        Reserva daAna = dao.buscarPorCodigoCliente(ana).get(0);
        assertEquals(texto(dia1), daAna.getDataReserva(), "a data não pode ter mudado");
        assertEquals("Reservada", statusDaMesa(5, dia1), "a mesa original continua reservada");
    }

    @Test
    @DisplayName("Atualizar reserva que não existe devolve false")
    void atualizarInexistente() throws SQLException {
        Reserva fantasma = reserva(0, 5, hoje(), "Pendente");
        fantasma.setCodigo(9999);
        assertFalse(dao.atualizar(fantasma));
    }

    @Test
    @DisplayName("Remover a reserva devolve a mesa para Disponível")
    void removerLiberaAMesa() throws SQLException {
        LocalDate dia = hoje().plusDays(1);
        int codigo = criarReserva(criarCliente("Ana"), 5, dia, "Confirmada");

        assertTrue(dao.remover(codigo));

        assertTrue(dao.listar().isEmpty());
        assertEquals("Disponível", statusDaMesa(5, dia));
        assertFalse(dao.remover(codigo));
    }

    // ---------- buscas ----------
    @Test
    @DisplayName("Buscar por nome do cliente acha parte do nome; por código acha só as dele")
    void buscas() throws SQLException {
        int ana = criarCliente("Ana Souza");
        int bruno = criarCliente("Bruno Alves");
        LocalDate dia = hoje().plusDays(1);
        criarReserva(ana, 1, dia, "Confirmada");
        criarReserva(ana, 2, dia, "Pendente");
        criarReserva(bruno, 3, dia, "Confirmada");

        assertEquals(2, dao.buscarPorNomeCliente("souza").size());
        assertEquals(1, dao.buscarPorNomeCliente("BRUNO").size());
        assertTrue(dao.buscarPorNomeCliente("xyz").isEmpty());
        assertEquals(2, dao.buscarPorCodigoCliente(ana).size());
        assertEquals(1, dao.buscarPorCodigoCliente(bruno).size());
        assertTrue(dao.buscarPorCodigoCliente(9999).isEmpty());
    }

    // ---------- regras do banco ----------
    @Test
    @DisplayName("Cliente que não existe é recusado pelo banco (FK, SQLState 23503)")
    void clienteInexistente() throws SQLException {
        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(reserva(9999, 5, hoje(), "Pendente")));
        assertEquals(SqlState.FK_VIOLATION, e.getSQLState());
    }

    @Test
    @DisplayName("Status fora da lista é recusado pelo banco (CHECK, SQLState 23514)")
    void statusInvalido() throws SQLException {
        int cliente = criarCliente("Ana");
        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(reserva(cliente, 5, hoje(), "Aprovada")));
        assertEquals("23514", e.getSQLState());
    }
}
