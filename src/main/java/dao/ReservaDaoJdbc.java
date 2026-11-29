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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import models.Reserva;
import utils.Formatador;

/**
 *
 * @author Guilherme Luvison
 */
public class ReservaDaoJdbc implements ReservaDao {

    private static final String STATUS_CANCELADA = "Cancelada";
    private static final String SELECT_RESERVAS = "SELECT r.codigo, r.codigo_cliente, c.nome AS nome_cliente, r.mesa, r.quantidade_pessoas, r.observacao, r.data_reserva, r.status FROM reservas r JOIN clientes c ON r.codigo_cliente = c.codigo";

    @Override
    public void cadastrar(Reserva reserva) throws SQLException {
        String sql = "INSERT INTO reservas (codigo_cliente, mesa, quantidade_pessoas, observacao, data_reserva, status) VALUES (?, ?, ?, ?, ?, ?) RETURNING codigo";
        LocalDate data = LocalDate.parse(reserva.getDataReserva(), Formatador.FORMATO_DATA);
        Transacao.executar(conexao -> {
            int codigo;
            try (PreparedStatement pstmt = conexao.prepareStatement(sql)) {
                pstmt.setInt(1, reserva.getCodigoCliente());
                pstmt.setInt(2, reserva.getMesa());
                pstmt.setInt(3, reserva.getQuantidadePessoas());
                pstmt.setString(4, reserva.getObservacao());
                pstmt.setDate(5, java.sql.Date.valueOf(data));
                pstmt.setString(6, reserva.getStatus());
                try (ResultSet rs = pstmt.executeQuery()) {
                    rs.next();
                    codigo = rs.getInt(1);
                }
            }
            if (!STATUS_CANCELADA.equals(reserva.getStatus())) {
                MesaVinculo.reservar(conexao, codigo, reserva.getMesa(), data);
            }
            return null;
        });
    }

    @Override
    public List<Reserva> listar() throws SQLException {
        List<Reserva> reservas = new ArrayList<>();
        String sql = SELECT_RESERVAS + " ORDER BY r.codigo";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql); ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                reservas.add(mapearReserva(rs));
            }
        }
        return reservas;
    }

    @Override
    public List<Reserva> buscarPorNomeCliente(String termo) throws SQLException {
        List<Reserva> reservas = new ArrayList<>();
        String sql = SELECT_RESERVAS + " WHERE c.nome ILIKE ? ORDER BY r.codigo";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setString(1, "%" + termo + "%");

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    reservas.add(mapearReserva(rs));
                }
            }
        }
        return reservas;
    }

    @Override
    public List<Reserva> buscarPorCodigoCliente(int codigoCliente) throws SQLException {
        List<Reserva> reservas = new ArrayList<>();
        String sql = SELECT_RESERVAS + " WHERE r.codigo_cliente = ? ORDER BY r.codigo";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, codigoCliente);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    reservas.add(mapearReserva(rs));
                }
            }
        }
        return reservas;
    }

    @Override
    public boolean atualizar(Reserva reserva) throws SQLException {
        String sql = "UPDATE reservas SET quantidade_pessoas = ?, observacao = ?, data_reserva = ?, status = ?  WHERE codigo = ? RETURNING mesa";
        LocalDate data = LocalDate.parse(reserva.getDataReserva(), Formatador.FORMATO_DATA);
        return Transacao.executar(conexao -> {
            int mesa;
            try (PreparedStatement pstmt = conexao.prepareStatement(sql)) {
                pstmt.setInt(1, reserva.getQuantidadePessoas());
                pstmt.setString(2, reserva.getObservacao());
                pstmt.setDate(3, java.sql.Date.valueOf(data));
                pstmt.setString(4, reserva.getStatus());
                pstmt.setInt(5, reserva.getCodigo());
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (!rs.next()) {
                        return false;
                    }
                    mesa = rs.getInt("mesa");
                }
            }
            MesaVinculo.liberarReserva(conexao, reserva.getCodigo());
            if (!STATUS_CANCELADA.equals(reserva.getStatus())) {
                MesaVinculo.reservar(conexao, reserva.getCodigo(), mesa, data);
            }
            return true;
        });
    }

    @Override
    public boolean remover(int codigo) throws SQLException {
        String sql = "DELETE FROM reservas WHERE codigo = ?";

        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, codigo);
            return pstmt.executeUpdate() > 0;
        }
    }

    private Reserva mapearReserva(ResultSet rs) throws SQLException {
        Reserva reserva = new Reserva();
        reserva.setCodigo(rs.getInt("codigo"));
        reserva.setCodigoCliente(rs.getInt("codigo_cliente"));
        reserva.setNomeCliente(rs.getString("nome_cliente"));
        reserva.setMesa(rs.getInt("mesa"));
        reserva.setQuantidadePessoas(rs.getInt("quantidade_pessoas"));
        reserva.setObservacao(rs.getString("observacao"));
        reserva.setDataReserva(Formatador.formatarData(rs.getDate("data_reserva")));
        reserva.setStatus(rs.getString("status"));
        return reserva;
    }
}
