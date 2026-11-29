/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import database.ConexaoBanco;
import database.Transacao;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import models.Pedido;
import utils.Formatador;

/**
 *
 * @author Guilherme Luvison
 */
public class PedidoDaoJdbc implements PedidoDao {

    private static final String STATUS_CANCELADO = "Cancelado";
    private static final String DATA_MESA = "COALESCE((SELECT rv.data_reserva FROM reservas rv WHERE rv.codigo = p.codigo_reserva), p.momento_pedido::date)";
    private static final String SELECT_PEDIDOS = "SELECT p.codigo, p.codigo_cliente, c.nome AS nome_cliente, p.codigo_reserva, p.mesa, p.quantidade_pessoas, p.momento_pedido, p.status FROM pedidos p JOIN clientes c ON p.codigo_cliente = c.codigo";

    @Override
    public void cadastrar(Pedido pedido) throws SQLException {
        String sql = "INSERT INTO pedidos AS p (codigo_cliente, codigo_reserva, mesa, quantidade_pessoas, status) VALUES (?, ?, ?, ?, ?) RETURNING p.codigo, " + DATA_MESA + " AS data_mesa";
        Transacao.executar(conexao -> {
            int codigo;
            LocalDate data;
            try (PreparedStatement pstmt = conexao.prepareStatement(sql)) {
                pstmt.setInt(1, pedido.getCodigoCliente());
                if (pedido.getCodigoReserva() == null) { // Código de reserva é opcional. If envia NULL quando não há reserva vinculada
                    pstmt.setNull(2, Types.INTEGER);
                } else {
                    pstmt.setInt(2, pedido.getCodigoReserva());
                }
                pstmt.setInt(3, pedido.getMesa());
                pstmt.setInt(4, pedido.getQuantidadePessoas());
                pstmt.setString(5, pedido.getStatus());
                try (ResultSet rs = pstmt.executeQuery()) {
                    rs.next();
                    codigo = rs.getInt("codigo");
                    data = rs.getDate("data_mesa").toLocalDate();
                }
            }
            if (!STATUS_CANCELADO.equals(pedido.getStatus())) {
                MesaVinculo.ocuparPedido(conexao, codigo, pedido.getMesa(), data);
            }
            return null;
        });
    }

    @Override
    public List<Pedido> listar() throws SQLException {
        List<Pedido> pedidos = new ArrayList<>();
        String sql = SELECT_PEDIDOS + " ORDER BY p.codigo";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql); ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                pedidos.add(mapearPedido(rs));
            }
        }
        return pedidos;
    }

    @Override
    public List<Pedido> buscarPorNomeCliente(String termo) throws SQLException {
        List<Pedido> pedidos = new ArrayList<>();
        String sql = SELECT_PEDIDOS + " WHERE c.nome ILIKE ? ORDER BY p.codigo";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setString(1, "%" + termo + "%");

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    pedidos.add(mapearPedido(rs));
                }
            }
        }
        return pedidos;
    }

    @Override
    public List<Pedido> buscarPorCodigoCliente(int codigoCliente) throws SQLException {
        List<Pedido> pedidos = new ArrayList<>();
        String sql = SELECT_PEDIDOS + " WHERE p.codigo_cliente = ? ORDER BY p.codigo";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, codigoCliente);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    pedidos.add(mapearPedido(rs));
                }
            }
        }
        return pedidos;
    }

    @Override
    public List<Pedido> buscarPorCodigoReserva(int codigoReserva) throws SQLException {
        List<Pedido> pedidos = new ArrayList<>();
        String sql = SELECT_PEDIDOS + " WHERE p.codigo_reserva = ? ORDER BY p.codigo";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, codigoReserva);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    pedidos.add(mapearPedido(rs));
                }
            }
        }
        return pedidos;
    }

    @Override
    public boolean atualizar(Pedido pedido) throws SQLException {
        String sql = "UPDATE pedidos AS p SET mesa = ?, quantidade_pessoas = ?, status = ?  WHERE p.codigo = ? RETURNING " + DATA_MESA + " AS data_mesa";
        return Transacao.executar(conexao -> {
            LocalDate data;
            try (PreparedStatement pstmt = conexao.prepareStatement(sql)) {
                pstmt.setInt(1, pedido.getMesa());
                pstmt.setInt(2, pedido.getQuantidadePessoas());
                pstmt.setString(3, pedido.getStatus());
                pstmt.setInt(4, pedido.getCodigo());
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (!rs.next()) {
                        return false;
                    }
                    data = rs.getDate("data_mesa").toLocalDate();
                }
            }
            MesaVinculo.liberarPedido(conexao, pedido.getCodigo());
            if (!STATUS_CANCELADO.equals(pedido.getStatus())) {
                MesaVinculo.ocuparPedido(conexao, pedido.getCodigo(), pedido.getMesa(), data);
            }
            return true;
        });
    }

    @Override
    public boolean remover(int codigo) throws SQLException {
        String sql = "DELETE FROM pedidos WHERE codigo = ?";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, codigo);
            return pstmt.executeUpdate() > 0;
        }
    }

    private Pedido mapearPedido(ResultSet rs) throws SQLException {
        Pedido pedido = new Pedido();
        pedido.setCodigo(rs.getInt("codigo"));
        pedido.setCodigoCliente(rs.getInt("codigo_cliente"));
        pedido.setNomeCliente(rs.getString("nome_cliente"));
        pedido.setCodigoReserva(rs.getObject("codigo_reserva", Integer.class)); // getObject com o tipo Integer.class retorna NULL quando a coluna está vazia, getInt devolveria 0.
        pedido.setMesa(rs.getInt("mesa"));
        pedido.setQuantidadePessoas(rs.getInt("quantidade_pessoas"));
        pedido.setMomentoPedido(Formatador.formatarDataHora(rs.getTimestamp("momento_pedido")));
        pedido.setStatus(rs.getString("status"));
        return pedido;
    }
}
