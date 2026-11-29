/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package database;

import java.sql.Connection;
import java.sql.SQLException;

/**
 *
 * @author Guilherme Luvison
 */
public class Transacao {

    private Transacao() {
    }

    @FunctionalInterface
    public interface Operacao<T> {

        T executar(Connection conexao) throws SQLException;
    }

    public static <T> T executar(Operacao<T> operacao) throws SQLException {
        try (Connection conexao = ConexaoBanco.obter()) {
            conexao.setAutoCommit(false);
            try {
                T resultado = operacao.executar(conexao);
                conexao.commit();
                return resultado;
            } catch (SQLException | RuntimeException e) {
                conexao.rollback();
                throw e;
            }
        }
    }
}
