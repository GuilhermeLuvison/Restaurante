package controllers;

import static org.junit.jupiter.api.Assertions.*;

import dao.ItemCardapioDao;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import models.ItemCardapio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ItemCardapioControllerTest {

    static class ItemCardapioDaoFalso implements ItemCardapioDao {

        ItemCardapio cadastrado;
        ItemCardapio atualizado;
        Integer removido;
        String termoBuscado;
        boolean atualizarRetorna = true;
        boolean removerRetorna = true;
        List<ItemCardapio> lista = new ArrayList<>();

        @Override
        public void cadastrar(ItemCardapio itemCardapio) {
            cadastrado = itemCardapio;
        }

        @Override
        public List<ItemCardapio> listar() {
            return lista;
        }

        @Override
        public List<ItemCardapio> buscarPorNome(String termo) {
            termoBuscado = termo;
            return lista;
        }

        @Override
        public boolean atualizar(ItemCardapio itemCardapio) {
            atualizado = itemCardapio;
            return atualizarRetorna;
        }

        @Override
        public boolean remover(int codigo) {
            removido = codigo;
            return removerRetorna;
        }
    }

    private ItemCardapioDaoFalso dao;
    private ItemCardapioController controller;

    @BeforeEach
    void montarCenario() {
        dao = new ItemCardapioDaoFalso();
        controller = new ItemCardapioController(dao);
    }

    private void cadastrar(String nome, String ingredientes, String categoria, String tipoPrato, double preco, String tempo) throws SQLException {
        controller.cadastrar(nome, ingredientes, categoria, tipoPrato, preco, tempo);
    }

    // ---------- cadastrar: caminho feliz ----------
    @Test
    @DisplayName("Cadastra item válido e entrega todos os campos ao DAO")
    void cadastraItemValido() throws SQLException {
        cadastrar("Tiramisu", "Café, mascarpone, cacau", "Sobremesas", "Sobremesa", 26.0, "15 minutos");

        assertEquals("Tiramisu", dao.cadastrado.getNome());
        assertEquals("Café, mascarpone, cacau", dao.cadastrado.getIngredientes());
        assertEquals("Sobremesas", dao.cadastrado.getCategoria());
        assertEquals("Sobremesa", dao.cadastrado.getTipoPrato());
        assertEquals(26.0, dao.cadastrado.getPreco(), 0.001);
        assertEquals("15 minutos", dao.cadastrado.getTempoPreparo());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Entrada", "Prato Principal", "Sobremesa"})
    @DisplayName("Os três tipos de prato do banco são aceitos")
    void aceitaOsTresTipos(String tipo) throws SQLException {
        cadastrar("X", "Y", "Z", tipo, 10.0, "5 min");
        assertEquals(tipo, dao.cadastrado.getTipoPrato());
    }

    // ---------- cadastrar: campos em branco ----------
    @Test
    @DisplayName("Nome, ingredientes, categoria e tempo em branco são recusados")
    void recusaCamposEmBranco() {
        assertThrows(IllegalArgumentException.class, () -> cadastrar(" ", "Y", "Z", "Entrada", 10.0, "5 min"));
        assertThrows(IllegalArgumentException.class, () -> cadastrar("X", "", "Z", "Entrada", 10.0, "5 min"));
        assertThrows(IllegalArgumentException.class, () -> cadastrar("X", "Y", "", "Entrada", 10.0, "5 min"));
        assertThrows(IllegalArgumentException.class, () -> cadastrar("X", "Y", "Z", "Entrada", 10.0, ""));
        assertNull(dao.cadastrado);
    }

    // ---------- cadastrar: tipo de prato ----------
    @ParameterizedTest
    @ValueSource(strings = {"", "Bebida", "entrada"})
    @DisplayName("Tipo de prato vazio ou fora da lista é recusado")
    void recusaTipoInvalido(String tipo) {
        assertThrows(IllegalArgumentException.class, () -> cadastrar("X", "Y", "Z", tipo, 10.0, "5 min"));
        assertNull(dao.cadastrado);
    }

    @Test
    @DisplayName("Mensagem do tipo de prato inválido lista as opções")
    void mensagemDoTipoInvalido() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> cadastrar("X", "Y", "Z", "Bebida", 10.0, "5 min"));
        assertEquals("Tipo de Prato inválido: deve ser Entrada, Prato Principal ou Sobremesa.", e.getMessage());
    }

    // ---------- cadastrar: preço (borda no zero) ----------
    @Test
    @DisplayName("Preço 0 (borda) é aceito")
    void aceitaPrecoZero() throws SQLException {
        cadastrar("Cortesia", "Água", "Bebidas", "Entrada", 0.0, "1 min");
        assertEquals(0.0, dao.cadastrado.getPreco(), 0.001);
    }

    @Test
    @DisplayName("Preço logo abaixo de zero (borda) é recusado")
    void recusaPrecoNegativo() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> cadastrar("X", "Y", "Z", "Entrada", -0.01, "5 min"));
        assertEquals("Preço inválido: não pode ser negativo!", e.getMessage());
        assertNull(dao.cadastrado);
    }

    // ---------- cadastrar: limite de 100 caracteres (VARCHAR(100)) ----------
    @Test
    @DisplayName("Categoria com exatamente 100 caracteres (borda) é aceita")
    void aceitaCategoriaComCemCaracteres() throws SQLException {
        cadastrar("X", "Y", "c".repeat(100), "Entrada", 1.0, "5 min");
        assertEquals(100, dao.cadastrado.getCategoria().length());
    }

    @Test
    @DisplayName("Categoria com 101 caracteres (borda) é recusada")
    void recusaCategoriaComCentoEUmCaracteres() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> cadastrar("X", "Y", "c".repeat(101), "Entrada", 1.0, "5 min"));
        assertEquals("Categoria inválida: máximo de 100 caracteres.", e.getMessage());
    }

    @Test
    @DisplayName("Tempo de preparo com 100 caracteres é aceito e com 101 é recusado (bordas)")
    void limiteDoTempoDePreparo() throws SQLException {
        cadastrar("X", "Y", "Z", "Entrada", 1.0, "t".repeat(100));
        assertEquals(100, dao.cadastrado.getTempoPreparo().length());

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> cadastrar("X", "Y", "Z", "Entrada", 1.0, "t".repeat(101)));
        assertEquals("Tempo de Preparo inválido: máximo de 100 caracteres.", e.getMessage());
    }

    // ---------- atualizar ----------
    @Test
    @DisplayName("Atualiza nome, ingredientes, categoria, preço e tempo")
    void atualizaItem() throws SQLException {
        controller.atualizar(4, "Novo", "Ing", "Cat", 30.5, "20 min");

        assertEquals(4, dao.atualizado.getCodigo());
        assertEquals("Novo", dao.atualizado.getNome());
        assertEquals("Ing", dao.atualizado.getIngredientes());
        assertEquals("Cat", dao.atualizado.getCategoria());
        assertEquals(30.5, dao.atualizado.getPreco(), 0.001);
        assertEquals("20 min", dao.atualizado.getTempoPreparo());
    }

    @Test
    @DisplayName("Atualizar com dados inválidos é recusado e o DAO nem é chamado")
    void atualizarRecusaDadosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(4, "", "Ing", "Cat", 1.0, "5"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(4, "N", "", "Cat", 1.0, "5"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(4, "N", "Ing", "", 1.0, "5"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(4, "N", "Ing", "Cat", -1.0, "5"));
        assertThrows(IllegalArgumentException.class, () -> controller.atualizar(4, "N", "Ing", "Cat", 1.0, ""));
        assertNull(dao.atualizado);
    }

    @Test
    @DisplayName("Atualizar item que não existe avisa o código")
    void atualizarItemInexistente() {
        dao.atualizarRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.atualizar(99, "N", "I", "C", 1.0, "5"));
        assertEquals("Nenhum item de cardápio encontrado com o Código 99.", e.getMessage());
    }

    // ---------- remover, listar e buscar ----------
    @Test
    @DisplayName("Remove item existente")
    void removeItem() throws SQLException {
        controller.remover(2);
        assertEquals(2, dao.removido);
    }

    @Test
    @DisplayName("Remover item que não existe avisa o código")
    void removerItemInexistente() {
        dao.removerRetorna = false;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> controller.remover(99));
        assertEquals("Nenhum item de cardápio encontrado com o Código 99.", e.getMessage());
    }

    @Test
    @DisplayName("Listar e buscar repassam ao DAO")
    void listaEBusca() throws SQLException {
        assertSame(dao.lista, controller.listar());
        assertSame(dao.lista, controller.buscarPorNome("tir"));
        assertEquals("tir", dao.termoBuscado);
    }
}
