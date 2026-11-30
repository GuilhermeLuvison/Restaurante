package dao;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import models.Cliente;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClienteDaoJdbcTest extends BancoTesteBase {

    private final ClienteDaoJdbc dao = new ClienteDaoJdbc();

    private static Cliente cliente(String nome, String cpf) {
        return new Cliente(nome, cpf, "51 99123-4567", "contato@email.com", "14/03/1995", null);
    }

    @Test
    @DisplayName("Grava e lê de volta todos os campos, com datas no formato dd/MM/yyyy")
    void gravaELeDeVolta() throws SQLException {
        dao.cadastrar(cliente("Ana Souza", "12345678901"));

        List<Cliente> clientes = dao.listar();

        assertEquals(1, clientes.size());
        Cliente lido = clientes.get(0);
        assertEquals("Ana Souza", lido.getNome());
        assertEquals("12345678901", lido.getCpf());
        assertEquals("51 99123-4567", lido.getTelefone());
        assertEquals("contato@email.com", lido.getEmail());
        assertEquals("14/03/1995", lido.getDataNascimento());
        assertEquals(texto(hoje()), lido.getDataCadastro());
        assertTrue(lido.getCodigo() > 0);
    }

    @Test
    @DisplayName("Listar devolve os clientes na ordem do código")
    void listaNaOrdemDoCodigo() throws SQLException {
        dao.cadastrar(cliente("Zeca", "11111111111"));
        dao.cadastrar(cliente("Abel", "22222222222"));

        List<Cliente> clientes = dao.listar();

        assertEquals(List.of("Zeca", "Abel"), clientes.stream().map(Cliente::getNome).toList());
    }

    @Test
    @DisplayName("Buscar por nome acha parte do nome, sem diferenciar maiúsculas")
    void buscaPorParteDoNome() throws SQLException {
        dao.cadastrar(cliente("Ana Souza", "11111111111"));
        dao.cadastrar(cliente("Mariana Lima", "22222222222"));
        dao.cadastrar(cliente("Bruno Alves", "33333333333"));

        List<Cliente> achados = dao.buscarPorNome("ANA");

        assertEquals(List.of("Ana Souza", "Mariana Lima"), achados.stream().map(Cliente::getNome).toList());
    }

    @Test
    @DisplayName("Buscar nome que ninguém tem devolve lista vazia")
    void buscaSemResultado() throws SQLException {
        dao.cadastrar(cliente("Ana Souza", "11111111111"));
        assertTrue(dao.buscarPorNome("xyz").isEmpty());
    }

    @Test
    @DisplayName("Atualizar muda nome, telefone e e-mail, mas não o CPF nem o nascimento")
    void atualizaSoOsCamposPermitidos() throws SQLException {
        dao.cadastrar(cliente("Ana Souza", "12345678901"));
        Cliente salvo = dao.listar().get(0);

        Cliente alterado = cliente("Ana Maria", "99999999999");
        alterado.setCodigo(salvo.getCodigo());
        alterado.setTelefone("51 98888-0000");
        alterado.setEmail("novo@email.com");
        alterado.setDataNascimento("01/01/2000");

        assertTrue(dao.atualizar(alterado));

        Cliente lido = dao.listar().get(0);
        assertEquals("Ana Maria", lido.getNome());
        assertEquals("51 98888-0000", lido.getTelefone());
        assertEquals("novo@email.com", lido.getEmail());
        assertEquals("12345678901", lido.getCpf());
        assertEquals("14/03/1995", lido.getDataNascimento());
    }

    @Test
    @DisplayName("Atualizar cliente que não existe devolve false")
    void atualizarInexistente() throws SQLException {
        Cliente fantasma = cliente("Ninguém", "12345678901");
        fantasma.setCodigo(9999);
        assertFalse(dao.atualizar(fantasma));
    }

    @Test
    @DisplayName("Remover apaga o cliente; remover de novo devolve false")
    void removeCliente() throws SQLException {
        dao.cadastrar(cliente("Ana Souza", "12345678901"));
        int codigo = dao.listar().get(0).getCodigo();

        assertTrue(dao.remover(codigo));
        assertTrue(dao.listar().isEmpty());
        assertFalse(dao.remover(codigo));
    }

    @Test
    @DisplayName("CPF repetido é recusado pelo banco (UNIQUE, SQLState 23505)")
    void cpfDuplicado() throws SQLException {
        dao.cadastrar(cliente("Ana Souza", "12345678901"));

        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(cliente("Outra Ana", "12345678901")));

        assertEquals("23505", e.getSQLState());
        assertEquals(1, dao.listar().size());
    }

    @Test
    @DisplayName("Cliente com 17 anos é recusado pelo banco (CHECK, SQLState 23514)")
    void menorDeIdadeRecusadoPeloBanco() throws SQLException {
        Cliente menor = cliente("Menor", "12345678901");
        menor.setDataNascimento(texto(hoje().minusYears(17)));

        SQLException e = assertThrows(SQLException.class, () -> dao.cadastrar(menor));

        assertEquals("23514", e.getSQLState());
    }

    @Test
    @DisplayName("Cliente que faz 18 anos hoje (borda) é aceito pelo banco")
    void dezoitoAnosHojeAceitoPeloBanco() throws SQLException {
        Cliente limite = cliente("No limite", "12345678901");
        limite.setDataNascimento(texto(hoje().minusYears(18)));

        dao.cadastrar(limite);

        assertEquals(1, dao.listar().size());
    }

    @Test
    @DisplayName("Cliente com pedido não pode ser removido (RESTRICT, SQLState 23503)")
    void clienteComPedidoNaoPodeSerRemovido() throws SQLException {
        int codigo = criarCliente("Com pedido");
        criarPedidoSemMesa(codigo, 3);

        SQLException e = assertThrows(SQLException.class, () -> dao.remover(codigo));

        assertTrue(Set.of("23503", "23001").contains(e.getSQLState()), "SQLState recebido: " + e.getSQLState());
        assertEquals(1, dao.listar().size());
    }
}
