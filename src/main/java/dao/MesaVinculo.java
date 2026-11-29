/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import database.SqlState;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import utils.Formatador;

/**
 *
 * @author Guilherme Luvison
 */
final class MesaVinculo {

    // Se a mesa não tem registro na data: cria. Se está Disponível: vincula. Se está ocupada por outro: 0 linhas afetadas (recusa)
    private static final String SQL_RESERVAR = "INSERT INTO mesas (numero, data_mesa, codigo_reserva) VALUES (?, ?, ?) "
            + "ON CONFLICT (numero, data_mesa) DO UPDATE SET codigo_reserva = EXCLUDED.codigo_reserva "
            + "WHERE mesas.codigo_reserva IS NULL "
            + "AND (mesas.codigo_pedido IS NULL OR mesas.codigo_pedido IN (SELECT codigo FROM pedidos WHERE codigo_reserva = EXCLUDED.codigo_reserva))";

    // Igual ao anterior, mas aceita uma mesa reservada quando a reserva é a do próprio pedido
    private static final String SQL_OCUPAR = "INSERT INTO mesas (numero, data_mesa, codigo_pedido) VALUES (?, ?, ?) "
            + "ON CONFLICT (numero, data_mesa) DO UPDATE SET codigo_pedido = EXCLUDED.codigo_pedido "
            + "WHERE mesas.codigo_pedido IS NULL "
            + "AND (mesas.codigo_reserva IS NULL OR mesas.codigo_reserva = (SELECT codigo_reserva FROM pedidos WHERE codigo = EXCLUDED.codigo_pedido))";

    private MesaVinculo() {
    }

    static void reservar(Connection conexao, int codigoReserva, int numero, LocalDate data) throws SQLException {
        vincular(conexao, SQL_RESERVAR, codigoReserva, numero, data);
    }

    static void ocuparPedido(Connection conexao, int codigoPedido, int numero, LocalDate data) throws SQLException {
        vincular(conexao, SQL_OCUPAR, codigoPedido, numero, data);
    }

    // O registro da mesa continua existindo; o banco recalcula o status (Reservada ou Disponível)
    static void liberarReserva(Connection conexao, int codigoReserva) throws SQLException {
        desvincular(conexao, "UPDATE mesas SET codigo_reserva = NULL WHERE codigo_reserva = ?", codigoReserva);
    }

    static void liberarPedido(Connection conexao, int codigoPedido) throws SQLException {
        desvincular(conexao, "UPDATE mesas SET codigo_pedido = NULL WHERE codigo_pedido = ?", codigoPedido);
    }

    private static void vincular(Connection conexao, String sql, int codigo, int numero, LocalDate data) throws SQLException {
        try (PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, numero);
            pstmt.setDate(2, java.sql.Date.valueOf(data));
            pstmt.setInt(3, codigo);
            if (pstmt.executeUpdate() == 0) {
                throw new SQLException("A mesa " + numero + " já está reservada ou ocupada em " + data.format(Formatador.FORMATO_DATA) + ".", SqlState.MESA_INDISPONIVEL);
            }
        }
    }

    private static void desvincular(Connection conexao, String sql, int codigo) throws SQLException {
        try (PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, codigo);
            pstmt.executeUpdate();
        }
    }
}
