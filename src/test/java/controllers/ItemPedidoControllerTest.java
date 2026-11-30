package controllers;

import static org.junit.jupiter.api.Assertions.*;

import dao.ItemPedidoDao;
import database.SqlState;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import models.ItemPedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ItemPedidoControllerTest {

    static class ItemPedidoDaoFalso implements ItemPedidoDao {

        ItemPedido cadastrado;
        ItemPedido atualizado;
        Integer removido;
        Integer codigoPedidoBuscado;
        Integer codigoItemBuscado;
        String termoBuscado;
        SQLException erroAoCadastrar;
        boolean atualizarRetorna = true;
        boolean removerRetorna = true;
        List<ItemPedido> lista = new ArrayList<>();

        @Override
        public void cadastrar(ItemPedido itemPedido) throws SQLException {
            if (erroAoCadastrar != null) {
                throw erroAoCadastrar;
            }
            cadastrado = itemPedido;
        }

        @Override
        public List<ItemPedido> listar() {
            return lista;
        }

        @Override
        public List<ItemPedido> buscarPorNomeItemCardapio(String termo) {
            termoBuscado = termo;
            return lista;
        }

        @Override
        public List<ItemPedido> buscarPorCodigoPedido(int codigoPedido) {
            codigoPedidoBuscado = codigoPedido;
            return lista;
        }

        @Override
        public List<ItemPedido> buscarPorCodigoItemCardapio(int codigoItemCardapio) {
            codigoItemBuscado = codigoItemCardapio;
            return lista;
        }

        @Override
        public boolean atualizar(ItemPedido itemPedido) {
            atualizado = itemPedido;
            return atualizarRetorna;
        }

        @Override
        public boolean remover(int codigo) {
            removido = codigo;
            return removerRetorna;
        }
    }

    private ItemPedidoDaoFalso dao;
    private ItemPedidoController controller;

    @BeforeEach
    void montarCenario() {
        dao = new ItemPedidoDaoFalso();
        controller = new ItemPedidoController(dao);
    }

    // ---------- cadastrar ----------
    @Test
    @DisplayName("Cadastra item de pedido válido e entrega todos os campos ao DAO")
    void cadastraItemValido() throws SQLException {
        controller.cadastrar(2, 3, 4, 22.5, "Sem cebola");

        assertEquals(2, dao.cadastrado.getCodigoPedido());
        assertEquals(3, dao.cadastrado.getCodigoItemCardapio());
        assertEquals(4, dao.cadastrado.getQuantidade());
        assertEquals(22.5, dao.cadastrado.getPrecoUnitario(), 0.001);
        assertEquals("Sem cebola", dao.cadastrado.getObservacao());
    }

    @Test
    @DisplayName("Preço unitário 0 (borda) é aceito e observação é opcional")
    void aceitaPrecoZeroEObservacaoNull() throws SQLException {
        controller.cadastrar(1, 1, 1, 0.0, null);
        assertEquals(0.0, dao.cadastrado.getPrecoUnitario(), 0.001);
        assertNull(dao.cadastrado.getObservacao());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("Pedido 0 (borda) ou negativo é recusado")
    void recusaPedidoInvalido(int codigoPedido) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(codigoPedido, 1, 1, 1.0, null));
        assertEquals("Selecione um pedido válido.", e.getMessage());
        assertNull(dao.cadastrado);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("Item de cardápio 0 (borda) ou negativo é recusado")
    void recusaItemCardapioInvalido(int codigoItem) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, codigoItem, 1, 1.0, null));
        assertEquals("Selecione um item de cardápio válido.", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("Quantidade 0 (borda) ou negativa é recusada")
    void recusaQuantidadeInvalida(int quantidade) {
        assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, 1, quantidade, 1.0, null));
        assertNull(dao.cadastrado);
    }

    @Test
    @DisplayName("Preço unitário negativo é recusado")
    void recusaPrecoNegativo() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(1, 1, 1, -0.01, null));
        assertEquals("Preço unitário inválido: não pode ser negativo!", e.getMessage());
        assertNull(dao.cadastrado);
    }

    @Test
    @DisplayName("Pedido ou item que não existem (FK) viram mensagem amigável")
    void traduzViolacaoDeChaveEstrangeira() {
        dao.erroAoCadastrar = new SQLException("fk", SqlState.FK_VIOLATION);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.cadastrar(99, 99, 1, 1.0, null));
        assertEquals("Pedido ou Item de Cardápio não encontrados. Verifique os dados selecionados.", e.getMessage());
    }

    @Test
    @DisplayName("Outro erro do banco passa adiante")
    void repassaOutroErro() {
        dao.erroAoCadastrar = new SQLException("boom", "XX000");
        assertThrows(SQLException.class, () -> controller.cadastrar(1, 1, 1, 1.0, null));
    }

    // ---------- atualizar ----------
    @Test
    @DisplayName("Atualiza quantidade, preço unitário e observação")
    void atualizaItem() throws SQLException {
        controller.atualizar(6, 3, 25.0, "Bem passado");

        assertEquals(6, dao.atualizado.getCodigo());
        assertEquals(3, dao.atualizado.getQuantidade());
        assertEquals(25.0, dao.atualizado.getPrecoUnitario(), 0.001);
        assertEquals("Bem passado", dao.atualizado.getObservacao());
    }

    @Test
    @DisplayName("Atualizar com quantidade 0 ou preço negativo é recusado")
    void atualizarRecusaDadosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(6, 0, 1.0, null));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(6, 1, -1.0, null));
        assertNull(dao.atualizado);
    }

    @Test
    @DisplayName("Atualizar item que não existe avisa o código")
    void atualizarItemInexistente() {
        dao.atualizarRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(99, 1, 1.0, null));
        assertEquals("Nenhum item de pedido encontrado com o Código 99.", e.getMessage());
    }

    // ---------- remover, listar e buscar ----------
    @Test
    @DisplayName("Remove item existente")
    void removeItem() throws SQLException {
        controller.remover(5);
        assertEquals(5, dao.removido);
    }

    @Test
    @DisplayName("Remover item que não existe avisa o código")
    void removerItemInexistente() {
        dao.removerRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(99));
        assertEquals("Nenhum item de pedido encontrado com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("Listar e as três buscas repassam os parâmetros ao DAO")
    void listaEBuscas() throws SQLException {
        assertSame(dao.lista, controller.listar());
        assertSame(dao.lista, controller.buscarPorCodigoPedido(2));
        assertSame(dao.lista, controller.buscarPorCodigoItemCardapio(3));
        assertSame(dao.lista, controller.buscarPorNomeItemCardapio("tir"));
        assertEquals(2, dao.codigoPedidoBuscado);
        assertEquals(3, dao.codigoItemBuscado);
        assertEquals("tir", dao.termoBuscado);
    }
}
