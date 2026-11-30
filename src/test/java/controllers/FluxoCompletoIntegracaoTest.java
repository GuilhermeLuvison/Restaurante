package controllers;

import static org.junit.jupiter.api.Assertions.*;

import database.BancoTesteBase;
import java.sql.SQLException;
import java.time.LocalDate;
import models.Cliente;
import models.Mesa;
import models.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Integração de ponta a ponta na camada de negócio: controller de verdade + DAO de verdade + PostgreSQL de teste.
 * Aqui se confere que o erro técnico do banco chega à tela como mensagem amigável.
 */
class FluxoCompletoIntegracaoTest extends BancoTesteBase {

    private final ClienteController clientes = new ClienteController();
    private final ReservaController reservas = new ReservaController();
    private final PedidoController pedidos = new PedidoController();
    private final MesaController mesas = new MesaController();
    private final UsuarioController usuarios = new UsuarioController();

    @Test
    @DisplayName("CPF digitado com pontuação é gravado só com dígitos")
    void cpfEGravadoSoComDigitos() throws SQLException {
        clientes.cadastrar("Ana Souza", "123.456.789-01", "51 99123-4567", "ana@email.com", "14/03/1995");

        Cliente salvo = clientes.listar().get(0);

        assertEquals("12345678901", salvo.getCpf());
    }

    @Test
    @DisplayName("Cadastrar o mesmo CPF duas vezes mostra a mensagem amigável, não o erro do PostgreSQL")
    void cpfDuplicadoMostraMensagemAmigavel() throws SQLException {
        clientes.cadastrar("Ana Souza", "123.456.789-01", null, null, "14/03/1995");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> clientes.cadastrar("Outra Ana", "12345678901", null, null, "01/01/1990"));

        assertEquals("Já existe um cliente cadastrado com este CPF.", e.getMessage());
        assertEquals(1, clientes.listar().size());
    }

    @Test
    @DisplayName("Regressão: reserva em 31/02 é recusada e não grava nada (antes virava 29/02)")
    void reservaEmDataInexistenteNaoGravaNada() throws SQLException {
        int cliente = criarCliente("Ana");

        assertThrows(IllegalArgumentException.class, () -> reservas.cadastrar(cliente, 5, 2, null, "31/02/2030", "Confirmada"));

        assertTrue(reservas.listar().isEmpty());
        assertTrue(mesas.listar().isEmpty());
    }

    @Test
    @DisplayName("Reserva ocupa a mesa; pedido avulso na mesma mesa recebe a mensagem com a dica da reserva")
    void pedidoAvulsoEmMesaReservadaMostraDica() throws SQLException {
        LocalDate dia = hoje();
        int ana = criarCliente("Ana");
        int bruno = criarCliente("Bruno");
        reservas.cadastrar(ana, 7, 2, null, texto(dia), "Confirmada");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> pedidos.cadastrar(bruno, null, 7, 2, "Em preparo"));

        assertTrue(e.getMessage().startsWith("A mesa 7 já está reservada ou ocupada em " + texto(dia) + "."));
        assertTrue(e.getMessage().contains("selecione-a no pedido"));
        assertTrue(pedidos.listar().isEmpty());
    }

    @Test
    @DisplayName("Fluxo feliz: reserva, depois pedido da reserva, e a mesa passa de Reservada para Ocupada")
    void reservaDepoisPedidoDaReserva() throws SQLException {
        LocalDate dia = hoje();
        int ana = criarCliente("Ana Souza");
        reservas.cadastrar(ana, 7, 2, "Aniversário", texto(dia), "Confirmada");
        int codigoReserva = reservas.listar().get(0).getCodigo();

        assertEquals("Reservada", mesas.buscar("7").get(0).getStatus());

        pedidos.cadastrar(ana, codigoReserva, 7, 2, "Em preparo");

        Mesa mesa = mesas.buscar("7").get(0);
        assertEquals("Ocupada", mesa.getStatus());
        assertEquals("Ana Souza", mesa.getNomeCliente());
    }

    @Test
    @DisplayName("Cancelar o pedido pelo controller devolve a mesa para Disponível")
    void cancelarPedidoLiberaAMesa() throws SQLException {
        int ana = criarCliente("Ana");
        pedidos.cadastrar(ana, null, 4, 2, "Em preparo");
        int codigoPedido = pedidos.listar().get(0).getCodigo();

        pedidos.atualizar(codigoPedido, 4, 2, "Cancelado");

        assertEquals("Disponível", mesas.buscar("disponivel").get(0).getStatus());
    }

    @Test
    @DisplayName("A busca única de mesas escolhe o critério pelo termo: número, data e status")
    void buscaUnicaDeMesas() throws SQLException {
        LocalDate dia = hoje().plusDays(1);
        mesas.cadastrar(3, texto(dia));
        mesas.cadastrar(8, texto(dia));

        assertEquals(2, mesas.buscar("").size());
        assertEquals(1, mesas.buscar("8").size());
        assertEquals(2, mesas.buscar(texto(dia)).size());
        assertEquals(2, mesas.buscar("Disponível").size());
        assertTrue(mesas.buscar("Ocupada").isEmpty());
    }

    @Test
    @DisplayName("Mesa duplicada mostra mensagem amigável; mesa ocupada não pode ser removida")
    void regrasDeMesaChegamComoMensagem() throws SQLException {
        LocalDate dia = hoje();
        mesas.cadastrar(3, texto(dia));

        IllegalArgumentException duplicada = assertThrows(IllegalArgumentException.class, () -> mesas.cadastrar(3, texto(dia)));
        assertEquals("A mesa 3 já está registrada em " + texto(dia) + ".", duplicada.getMessage());

        pedidos.cadastrar(criarCliente("Ana"), null, 3, 2, "Em preparo");
        int codigoMesa = mesas.buscar("3").get(0).getCodigo();
        IllegalArgumentException ocupada = assertThrows(IllegalArgumentException.class, () -> mesas.remover(codigoMesa));
        assertTrue(ocupada.getMessage().contains("não pode ser removida"));
    }

    @Test
    @DisplayName("Login: cadastrar usuário, entrar com a senha certa e ser recusado com a errada")
    void loginDePonta() throws SQLException {
        usuarios.salvar("Maria Silva", "maria", "segredo123");

        Usuario logado = usuarios.autenticar("maria", "segredo123");
        assertEquals("Maria Silva", logado.getNome());

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> usuarios.autenticar("maria", "errada"));
        assertEquals("Login ou senha incorretos.", e.getMessage());

        IllegalArgumentException duplicado = assertThrows(IllegalArgumentException.class, () -> usuarios.salvar("Outra", "maria", "x"));
        assertEquals("Já existe um usuário cadastrado com este login.", duplicado.getMessage());
    }
}
