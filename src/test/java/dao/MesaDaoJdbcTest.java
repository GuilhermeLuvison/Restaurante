package dao;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import models.Mesa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MesaDaoJdbcTest extends BancoTesteBase {

    private final MesaDaoJdbc dao = new MesaDaoJdbc();
    private final LocalDate dia = LocalDate.of(2030, 10, 15);

    private int cadastrarEPegarCodigo(int numero, LocalDate data) throws SQLException {
        dao.cadastrar(new Mesa(numero, texto(data)));
        return dao.buscarPorNumero(numero).stream()
                .filter(m -> m.getDataMesa().equals(texto(data)))
                .findFirst().orElseThrow().getCodigo();
    }

    @Test
    @DisplayName("Cadastro manual cria mesa Disponível, sem reserva, sem pedido e sem cliente")
    void cadastraMesaDisponivel() throws SQLException {
        dao.cadastrar(new Mesa(4, texto(dia)));

        List<Mesa> mesas = dao.listar();

        assertEquals(1, mesas.size());
        Mesa lida = mesas.get(0);
        assertEquals(4, lida.getNumero());
        assertEquals(texto(dia), lida.getDataMesa());
        assertEquals("Disponível", lida.getStatus());
        assertNull(lida.getCodigoReserva());
        assertNull(lida.getCodigoPedido());
        assertNull(lida.getNomeCliente());
    }

    @Test
    @DisplayName("Listar ordena por data e, na mesma data, por número")
    void listaOrdenada() throws SQLException {
        dao.cadastrar(new Mesa(2, texto(dia.plusDays(1))));
        dao.cadastrar(new Mesa(9, texto(dia)));
        dao.cadastrar(new Mesa(1, texto(dia)));

        List<Mesa> mesas = dao.listar();

        assertEquals(List.of(1, 9, 2), mesas.stream().map(Mesa::getNumero).toList());
    }

    @Test
    @DisplayName("Mesa repetida na mesma data é recusada (UNIQUE, SQLState 23505)")
    void mesaDuplicada() throws SQLException {
        dao.cadastrar(new Mesa(4, texto(dia)));
        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(new Mesa(4, texto(dia))));
        assertEquals("23505", e.getSQLState());
    }

    @Test
    @DisplayName("Mesa 0 é recusada pelo banco (CHECK, SQLState 23514)")
    void mesaZeroRecusadaPeloBanco() {
        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(new Mesa(0, texto(dia))));
        assertEquals("23514", e.getSQLState());
    }

    @Test
    @DisplayName("Buscar por código acha a mesa; código que não existe devolve null")
    void buscaPorCodigo() throws SQLException {
        int codigo = cadastrarEPegarCodigo(4, dia);

        assertEquals(4, dao.buscarPorCodigo(codigo).getNumero());
        assertNull(dao.buscarPorCodigo(9999));
    }

    @Test
    @DisplayName("Buscar por data aceita data completa ou parcial")
    void buscaPorData() throws SQLException {
        dao.cadastrar(new Mesa(1, "15/10/2030"));
        dao.cadastrar(new Mesa(2, "20/11/2030"));

        assertEquals(1, dao.buscarPorData("15/10/2030").size());
        assertEquals(1, dao.buscarPorData("11/2030").size());
        assertEquals(2, dao.buscarPorData("2030").size());
        assertTrue(dao.buscarPorData("01/01").isEmpty());
    }

    @Test
    @DisplayName("Buscar por número acha só aquele número")
    void buscaPorNumero() throws SQLException {
        dao.cadastrar(new Mesa(4, texto(dia)));
        dao.cadastrar(new Mesa(4, texto(dia.plusDays(1))));
        dao.cadastrar(new Mesa(5, texto(dia)));

        assertEquals(2, dao.buscarPorNumero(4).size());
        assertTrue(dao.buscarPorNumero(99).isEmpty());
    }

    @Test
    @DisplayName("Buscar por status ignora acento e maiúsculas, e mostra o nome do cliente")
    void buscaPorStatus() throws SQLException {
        LocalDate amanha = hoje().plusDays(1);
        int ana = criarCliente("Ana Souza");
        dao.cadastrar(new Mesa(1, texto(amanha)));
        criarReserva(ana, 2, amanha, "Confirmada");

        List<Mesa> disponiveis = dao.buscarPorStatus("DISPONIVEL");
        List<Mesa> reservadas = dao.buscarPorStatus("reservada");

        assertEquals(1, disponiveis.size());
        assertEquals(1, disponiveis.get(0).getNumero());
        assertEquals(1, reservadas.size());
        assertEquals(2, reservadas.get(0).getNumero());
        assertEquals("Ana Souza", reservadas.get(0).getNomeCliente());
        assertTrue(dao.buscarPorStatus("ocupada").isEmpty());
    }

    @Test
    @DisplayName("Atualiza número e data de uma mesa Disponível")
    void atualizaMesaDisponivel() throws SQLException {
        int codigo = cadastrarEPegarCodigo(4, dia);
        Mesa alterada = new Mesa(9, texto(dia.plusDays(2)));
        alterada.setCodigo(codigo);

        assertTrue(dao.atualizar(alterada));

        Mesa lida = dao.buscarPorCodigo(codigo);
        assertEquals(9, lida.getNumero());
        assertEquals(texto(dia.plusDays(2)), lida.getDataMesa());
    }

    @Test
    @DisplayName("Mesa Reservada não pode ser atualizada nem removida")
    void mesaReservadaFicaProtegida() throws SQLException {
        LocalDate amanha = hoje().plusDays(1);
        criarReserva(criarCliente("Ana"), 2, amanha, "Confirmada");
        Mesa reservada = dao.buscarPorNumero(2).get(0);

        Mesa alterada = new Mesa(7, texto(amanha));
        alterada.setCodigo(reservada.getCodigo());

        assertFalse(dao.atualizar(alterada));
        assertFalse(dao.remover(reservada.getCodigo()));
        assertEquals(2, dao.buscarPorCodigo(reservada.getCodigo()).getNumero());
    }

    @Test
    @DisplayName("Mesa Ocupada não pode ser atualizada nem removida")
    void mesaOcupadaFicaProtegida() throws SQLException {
        int ana = criarCliente("Ana");
        new PedidoDaoJdbc().cadastrar(new models.Pedido(ana, null, null, 3, 2, null, "Em preparo"));
        Mesa ocupada = dao.buscarPorNumero(3).get(0);
        assertEquals("Ocupada", ocupada.getStatus());

        Mesa alterada = new Mesa(7, ocupada.getDataMesa());
        alterada.setCodigo(ocupada.getCodigo());

        assertFalse(dao.atualizar(alterada));
        assertFalse(dao.remover(ocupada.getCodigo()));
    }

    @Test
    @DisplayName("Remove mesa Disponível; remover de novo devolve false")
    void removeMesaDisponivel() throws SQLException {
        int codigo = cadastrarEPegarCodigo(4, dia);

        assertTrue(dao.remover(codigo));
        assertNull(dao.buscarPorCodigo(codigo));
        assertFalse(dao.remover(codigo));
    }
}
