/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import database.ConexaoBanco;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import models.Mesa;
import utils.Formatador;

/**
 *
 * @author Guilherme Luvison
 */
public class MesaDaoJdbc implements MesaDao {

    private static final String SELECT_MESAS = "SELECT m.codigo, m.numero, m.data_mesa, m.status, m.codigo_reserva, m.codigo_pedido, c.nome AS nome_cliente FROM mesas m LEFT JOIN reservas r ON m.codigo_reserva = r.codigo LEFT JOIN pedidos p ON m.codigo_pedido = p.codigo LEFT JOIN clientes c ON c.codigo = COALESCE(p.codigo_cliente, r.codigo_cliente)";
    private static final String ORDENACAO = " ORDER BY m.data_mesa, m.numero";

    // Cadastro manual: cria um registro sem reserva e sem pedido (status Disponível)
    @Override
    public void cadastrar(Mesa mesa) throws SQLException {
        String sql = "INSERT INTO mesas (numero, data_mesa) VALUES (?, ?)";
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, mesa.getNumero());
            pstmt.setDate(2, java.sql.Date.valueOf(LocalDate.parse(mesa.getDataMesa(), Formatador.FORMATO_DATA)));
            pstmt.executeUpdate();
        }
    }

    @Override
    public List<Mesa> listar() throws SQLException {
        return consultar(SELECT_MESAS + ORDENACAO, null);
    }

    @Override
    public Mesa buscarPorCodigo(int codigo) throws SQLException {
        List<Mesa> mesas = consultar(SELECT_MESAS + " WHERE m.codigo = ?" + ORDENACAO, codigo);
        return mesas.isEmpty() ? null : mesas.get(0);
    }

    @Override
    public List<Mesa> buscarPorData(String termo) throws SQLException {
        return consultar(SELECT_MESAS + " WHERE TO_CHAR(m.data_mesa, 'DD/MM/YYYY') LIKE ?" + ORDENACAO, "%" + termo + "%");
    }

    @Override
    public List<Mesa> buscarPorNumero(int numero) throws SQLException {
        return consultar(SELECT_MESAS + " WHERE m.numero = ?" + ORDENACAO, numero);
    }

    @Override
    public List<Mesa> buscarPorStatus(String termo) throws SQLException {
        return consultar(SELECT_MESAS + " WHERE translate(m.status, 'í', 'i') ILIKE ?" + ORDENACAO, "%" + semAcento(termo) + "%");
    }

    // Só mesas Disponíveis podem ser editadas
    @Override
    public boolean atualizar(Mesa mesa) throws SQLException {
        String sql = "UPDATE mesas SET numero = ?, data_mesa = ? WHERE codigo = ? AND codigo_reserva IS NULL AND codigo_pedido IS NULL";
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, mesa.getNumero());
            pstmt.setDate(2, java.sql.Date.valueOf(LocalDate.parse(mesa.getDataMesa(), Formatador.FORMATO_DATA)));
            pstmt.setInt(3, mesa.getCodigo());
            return pstmt.executeUpdate() > 0;
        }
    }

    // Só mesas Disponíveis podem ser removidas
    @Override
    public boolean remover(int codigo) throws SQLException {
        String sql = "DELETE FROM mesas WHERE codigo = ? AND codigo_reserva IS NULL AND codigo_pedido IS NULL";
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            pstmt.setInt(1, codigo);
            return pstmt.executeUpdate() > 0;
        }
    }

    private List<Mesa> consultar(String sql, Object parametro) throws SQLException {
        List<Mesa> mesas = new ArrayList<>();
        try (Connection conexao = ConexaoBanco.obter(); PreparedStatement pstmt = conexao.prepareStatement(sql)) {
            if (parametro instanceof Integer inteiro) {
                pstmt.setInt(1, inteiro);
            } else if (parametro instanceof String texto) {
                pstmt.setString(1, texto);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    mesas.add(mapearMesa(rs));
                }
            }
        }
        return mesas;
    }

    private static String semAcento(String texto) {
        return java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private Mesa mapearMesa(ResultSet rs) throws SQLException {
        Mesa mesa = new Mesa();
        mesa.setCodigo(rs.getInt("codigo"));
        mesa.setNumero(rs.getInt("numero"));
        mesa.setDataMesa(Formatador.formatarData(rs.getDate("data_mesa")));
        mesa.setStatus(rs.getString("status"));
        mesa.setCodigoReserva(rs.getObject("codigo_reserva", Integer.class));
        mesa.setCodigoPedido(rs.getObject("codigo_pedido", Integer.class));
        mesa.setNomeCliente(rs.getString("nome_cliente"));
        return mesa;
    }
}
