package dao;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import java.sql.SQLException;
import java.util.List;
import models.ItemCardapio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ItemCardapioDaoJdbcTest extends BancoTesteBase {

    private final ItemCardapioDaoJdbc dao = new ItemCardapioDaoJdbc();

    private static ItemCardapio item(String nome, String tipoPrato, double preco) {
        return new ItemCardapio(nome, "ingredientes de " + nome, "Categoria", tipoPrato, preco, "15 minutos");
    }

    @Test
    @DisplayName("Grava e lê de volta todos os campos, inclusive o preço decimal")
    void gravaELeDeVolta() throws SQLException {
        dao.cadastrar(item("Tiramisu", "Sobremesa", 26.50));

        List<ItemCardapio> itens = dao.listar();

        assertEquals(1, itens.size());
        ItemCardapio lido = itens.get(0);
        assertEquals("Tiramisu", lido.getNome());
        assertEquals("ingredientes de Tiramisu", lido.getIngredientes());
        assertEquals("Categoria", lido.getCategoria());
        assertEquals("Sobremesa", lido.getTipoPrato());
        assertEquals(26.50, lido.getPreco(), 0.001);
        assertEquals("15 minutos", lido.getTempoPreparo());
    }

    @Test
    @DisplayName("Buscar por nome acha parte do nome, sem diferenciar maiúsculas")
    void buscaPorParteDoNome() throws SQLException {
        dao.cadastrar(item("Risoto de Funghi", "Prato Principal", 48));
        dao.cadastrar(item("Risoto de Camarão", "Prato Principal", 62));
        dao.cadastrar(item("Pudim", "Sobremesa", 14));

        List<ItemCardapio> achados = dao.buscarPorNome("RISOTO");

        assertEquals(List.of("Risoto de Funghi", "Risoto de Camarão"), achados.stream().map(ItemCardapio::getNome).toList());
    }

    @Test
    @DisplayName("Atualizar muda os campos, mas o tipo de prato não é alterado")
    void atualizaMasMantemOTipoDePrato() throws SQLException {
        dao.cadastrar(item("Pudim", "Sobremesa", 14));
        ItemCardapio salvo = dao.listar().get(0);

        ItemCardapio alterado = item("Pudim de Leite", "Entrada", 16.90);
        alterado.setCodigo(salvo.getCodigo());

        assertTrue(dao.atualizar(alterado));

        ItemCardapio lido = dao.listar().get(0);
        assertEquals("Pudim de Leite", lido.getNome());
        assertEquals(16.90, lido.getPreco(), 0.001);
        assertEquals("Sobremesa", lido.getTipoPrato());
    }

    @Test
    @DisplayName("Atualizar item que não existe devolve false")
    void atualizarInexistente() throws SQLException {
        ItemCardapio fantasma = item("Fantasma", "Entrada", 1);
        fantasma.setCodigo(9999);
        assertFalse(dao.atualizar(fantasma));
    }

    @Test
    @DisplayName("Remover apaga o item; remover de novo devolve false")
    void removeItem() throws SQLException {
        dao.cadastrar(item("Pudim", "Sobremesa", 14));
        int codigo = dao.listar().get(0).getCodigo();

        assertTrue(dao.remover(codigo));
        assertTrue(dao.listar().isEmpty());
        assertFalse(dao.remover(codigo));
    }

    @Test
    @DisplayName("Tipo de prato fora da lista é recusado pelo banco (CHECK, SQLState 23514)")
    void tipoDePratoInvalidoRecusadoPeloBanco() {
        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(item("Suco", "Bebida", 8)));
        assertEquals("23514", e.getSQLState());
    }

    @Test
    @DisplayName("Item que já foi pedido não pode ser removido (SQLState 23503)")
    void itemJaPedidoNaoPodeSerRemovido() throws SQLException {
        int cliente = criarCliente("Ana");
        int pedido = criarPedidoSemMesa(cliente, 1);
        int itemCardapio = criarItemCardapio("Lasanha", 40);
        executar("INSERT INTO itenspedido (codigo_pedido, codigo_itenscardapio, quantidade, preco_unitario) VALUES ("
                + pedido + ", " + itemCardapio + ", 1, 40)");

        SQLException e = assertThrows(SQLException.class, () -> dao.remover(itemCardapio));

        assertEquals("23503", e.getSQLState());
        assertEquals(1, dao.listar().size());
    }
}
