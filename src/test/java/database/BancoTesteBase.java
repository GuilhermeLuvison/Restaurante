package database;

import dao.ReservaDaoJdbc;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import models.Reserva;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import utils.Formatador;

/**
 * Base dos testes de integração (DAO + PostgreSQL de verdade).
 *
 * As três regras do ensaio:
 * 1. Banco separado: só roda em um banco cujo nome termina em "_teste". O banco "restaurante" nunca entra.
 * 2. Cada um por si: cada teste cria o que precisa, ninguém conta com o id 1 nem com sobras de outro teste.
 * 3. Palco limpo: as tabelas são esvaziadas antes e depois de cada teste (TRUNCATE ... RESTART IDENTITY).
 *
 * Os DAOs abrem a própria conexão e dão commit, então o rollback do exemplo da aula não serve aqui:
 * o TRUNCATE faz o papel de "desmontar o palco".
 *
 * Banco usado: variável de ambiente DB_URL_TESTE (padrão jdbc:postgresql://localhost:5432/restaurante_teste).
 * Usuário e senha seguem o ConexaoBanco (DB_USUARIO e DB_SENHA, padrão postgres/postgres).
 */
public abstract class BancoTesteBase {

    protected static final String URL_TESTE_PADRAO = "jdbc:postgresql://localhost:5432/restaurante_teste";
    private static final AtomicInteger SEQUENCIA_CPF = new AtomicInteger(10_000_000);
    private static String propriedadeAnterior;

    @BeforeAll
    protected static void apontarParaOBancoDeTeste() throws Exception {
        String url = System.getenv("DB_URL_TESTE");
        if (url == null || url.isBlank()) {
            url = URL_TESTE_PADRAO;
        }
        if (!url.matches(".*_teste(\\?.*)?$")) {
            throw new IllegalStateException("Por segurança, os testes só rodam em banco cujo nome termina em _teste. URL recebida: " + url);
        }
        propriedadeAnterior = System.getProperty("db.url");
        System.setProperty("db.url", url);

        try (Connection conexao = ConexaoBanco.obter()) {
            if (!consultarTexto(conexao, "SELECT current_database()").endsWith("_teste")) {
                throw new IllegalStateException("O banco conectado não termina em _teste. Abortando para não apagar dados de verdade.");
            }
            if (consultarTexto(conexao, "SELECT to_regclass('public.clientes')") == null) {
                criarTabelas(conexao);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Banco de teste indisponível em " + url
                    + ". Crie-o uma vez com: createdb -U postgres restaurante_teste (as tabelas são criadas pelos testes). Causa: " + e.getMessage(), e);
        }
    }

    @AfterAll
    protected static void voltarConfiguracaoOriginal() {
        if (propriedadeAnterior == null) {
            System.clearProperty("db.url");
        } else {
            System.setProperty("db.url", propriedadeAnterior);
        }
    }

    @BeforeEach
    @AfterEach
    protected void limparTabelas() throws SQLException {
        executar("TRUNCATE TABLE itenspedido, mesas, pedidos, reservas, itenscardapio, clientes, usuarios RESTART IDENTITY CASCADE");
    }

    // ---------- apoio: montar cenários ----------
    private static void criarTabelas(Connection conexao) throws Exception {
        try (InputStream entrada = BancoTesteBase.class.getResourceAsStream("/sql/creates.sql")) {
            String script = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
            try (Statement stmt = conexao.createStatement()) {
                stmt.execute(script);
            }
        }
    }

    private static String consultarTexto(Connection conexao, String sql) throws SQLException {
        try (Statement stmt = conexao.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    protected static void executar(String sql) throws SQLException {
        try (Connection conexao = ConexaoBanco.obter(); Statement stmt = conexao.createStatement()) {
            stmt.execute(sql);
        }
    }

    /** Data de hoje segundo o próprio banco (é ela que o pedido usa como data da mesa). */
    protected static LocalDate hoje() throws SQLException {
        try (Connection conexao = ConexaoBanco.obter()) {
            return LocalDate.parse(consultarTexto(conexao, "SELECT CURRENT_DATE"));
        }
    }

    protected static String texto(LocalDate data) {
        return data.format(Formatador.FORMATO_DATA);
    }

    protected static int criarCliente(String nome) throws SQLException {
        String cpf = String.format("%011d", SEQUENCIA_CPF.incrementAndGet()); // 11 dígitos, sempre diferente
        return inserirRetornandoCodigo("INSERT INTO clientes (nome, cpf, data_nascimento) VALUES (?, ?, DATE '1990-01-01') RETURNING codigo", nome, cpf);
    }

    protected static int criarItemCardapio(String nome, double preco) throws SQLException {
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(
                "INSERT INTO itenscardapio (nome, ingredientes, categoria, tipo_prato, preco, tempo_preparo) VALUES (?, 'ingredientes', 'categoria', 'Prato Principal', ?, '10 min') RETURNING codigo")) {
            pstmt.setString(1, nome);
            pstmt.setDouble(2, preco);
            try (ResultSet rs = pstmt.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Pedido "cru", direto por SQL, sem mexer na tabela mesas. Serve de apoio para testar outras tabelas. */
    protected static int criarPedidoSemMesa(int codigoCliente, int mesa) throws SQLException {
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(
                "INSERT INTO pedidos (codigo_cliente, mesa, quantidade_pessoas, status) VALUES (?, ?, 2, 'Em preparo') RETURNING codigo")) {
            pstmt.setInt(1, codigoCliente);
            pstmt.setInt(2, mesa);
            try (ResultSet rs = pstmt.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Reserva criada pelo DAO de verdade (já vincula a mesa). Devolve o código gerado. */
    protected static int criarReserva(int codigoCliente, int mesa, LocalDate data, String status) throws SQLException {
        ReservaDaoJdbc dao = new ReservaDaoJdbc();
        Reserva reserva = new Reserva(null, mesa, 2, "obs", texto(data), status);
        reserva.setCodigoCliente(codigoCliente);
        dao.cadastrar(reserva);
        List<Reserva> doCliente = dao.buscarPorCodigoCliente(codigoCliente);
        return doCliente.get(doCliente.size() - 1).getCodigo();
    }

    /** Status que o banco calcula para a mesa naquele dia, ou null se a linha da mesa não existe. */
    protected static String statusDaMesa(int numero, LocalDate data) throws SQLException {
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(
                "SELECT status FROM mesas WHERE numero = ? AND data_mesa = ?")) {
            pstmt.setInt(1, numero);
            pstmt.setDate(2, java.sql.Date.valueOf(data));
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static int inserirRetornandoCodigo(String sql, String... parametros) throws SQLException {
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                pstmt.setString(i + 1, parametros[i]);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
