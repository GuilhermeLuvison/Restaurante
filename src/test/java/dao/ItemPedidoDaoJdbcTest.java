package dao;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import database.SqlState;
import java.sql.SQLException;
import java.util.List;
import models.ItemPedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ItemPedidoDaoJdbcTest extends BancoTesteBase {

    private final ItemPedidoDaoJdbc dao = new ItemPedidoDaoJdbc();
    private int pedido;
    private int lasanha;
    private int pudim;

    // Cada teste monta o seu próprio cenário: um pedido e dois itens de cardápio
    @BeforeEach
    void montarCenario() throws SQLException {
        pedido = criarPedidoSemMesa(criarCliente("Ana"), 3);
        lasanha = criarItemCardapio("Lasanha", 40.0);
        pudim = criarItemCardapio("Pudim", 14.0);
    }

    private ItemPedido item(int codigoPedido, int codigoItemCardapio, int quantidade, double precoUnitario, String observacao) {
        ItemPedido itemPedido = new ItemPedido();
        itemPedido.setCodigoPedido(codigoPedido);
        itemPedido.setCodigoItemCardapio(codigoItemCardapio);
        itemPedido.setQuantidade(quantidade);
        itemPedido.setPrecoUnitario(precoUnitario);
        itemPedido.setObservacao(observacao);
        return itemPedido;
    }

    @Test
    @DisplayName("Grava e lê de volta o item, com o nome do cardápio e o total calculado pelo banco")
    void gravaELeDeVolta() throws SQLException {
        dao.cadastrar(item(pedido, lasanha, 3, 22.5, "Sem cebola"));

        List<ItemPedido> itens = dao.listar();

        assertEquals(1, itens.size());
        ItemPedido lido = itens.get(0);
        assertEquals(pedido, lido.getCodigoPedido());
        assertEquals(lasanha, lido.getCodigoItemCardapio());
        assertEquals("Lasanha", lido.getNomeItemCardapio());
        assertEquals(3, lido.getQuantidade());
        assertEquals(22.5, lido.getPrecoUnitario(), 0.001);
        assertEquals(67.5, lido.getPrecoTotal(), 0.001, "preco_total = quantidade x preco_unitario, calculado pelo banco");
        assertEquals("Sem cebola", lido.getObservacao());
    }

    @Test
    @DisplayName("Atualizar recalcula o preço total")
    void atualizarRecalculaOTotal() throws SQLException {
        dao.cadastrar(item(pedido, lasanha, 3, 22.5, null));
        int codigo = dao.listar().get(0).getCodigo();

        ItemPedido alterado = item(pedido, lasanha, 2, 30.0, "Bem passado");
        alterado.setCodigo(codigo);
        assertTrue(dao.atualizar(alterado));

        ItemPedido lido = dao.listar().get(0);
        assertEquals(2, lido.getQuantidade());
        assertEquals(30.0, lido.getPrecoUnitario(), 0.001);
        assertEquals(60.0, lido.getPrecoTotal(), 0.001);
        assertEquals("Bem passado", lido.getObservacao());
    }

    @Test
    @DisplayName("Atualizar item que não existe devolve false")
    void atualizarInexistente() throws SQLException {
        ItemPedido fantasma = item(pedido, lasanha, 1, 1.0, null);
        fantasma.setCodigo(9999);
        assertFalse(dao.atualizar(fantasma));
    }

    @Test
    @DisplayName("Remover apaga o item; remover de novo devolve false")
    void removeItem() throws SQLException {
        dao.cadastrar(item(pedido, lasanha, 1, 40.0, null));
        int codigo = dao.listar().get(0).getCodigo();

        assertTrue(dao.remover(codigo));
        assertTrue(dao.listar().isEmpty());
        assertFalse(dao.remover(codigo));
    }

    @Test
    @DisplayName("Buscas por nome do item de cardápio, por pedido e por item de cardápio")
    void buscas() throws SQLException {
        int outroPedido = criarPedidoSemMesa(criarCliente("Bruno"), 5);
        dao.cadastrar(item(pedido, lasanha, 1, 40.0, null));
        dao.cadastrar(item(pedido, pudim, 2, 14.0, null));
        dao.cadastrar(item(outroPedido, lasanha, 1, 40.0, null));

        assertEquals(2, dao.buscarPorNomeItemCardapio("LASANHA").size());
        assertEquals(1, dao.buscarPorNomeItemCardapio("pud").size());
        assertTrue(dao.buscarPorNomeItemCardapio("xyz").isEmpty());
        assertEquals(2, dao.buscarPorCodigoPedido(pedido).size());
        assertEquals(1, dao.buscarPorCodigoPedido(outroPedido).size());
        assertEquals(2, dao.buscarPorCodigoItemCardapio(lasanha).size());
        assertEquals(1, dao.buscarPorCodigoItemCardapio(pudim).size());
    }

    @Test
    @DisplayName("Pedido ou item de cardápio que não existem são recusados pelo banco (FK, SQLState 23503)")
    void chavesEstrangeirasInvalidas() {
        SQLException semPedido = assertThrows(SQLException.class, () -> dao.cadastrar(item(9999, lasanha, 1, 1.0, null)));
        SQLException semItem = assertThrows(SQLException.class, () -> dao.cadastrar(item(pedido, 9999, 1, 1.0, null)));

        assertEquals(SqlState.FK_VIOLATION, semPedido.getSQLState());
        assertEquals(SqlState.FK_VIOLATION, semItem.getSQLState());
    }
}
