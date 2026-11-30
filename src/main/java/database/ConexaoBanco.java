/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 *
 * @author Guilherme Luvison
 */
public class ConexaoBanco {

    private static final String URL_PADRAO = "jdbc:postgresql://localhost:5432/restaurante";
    private static final String USUARIO_PADRAO = "postgres";
    private static final String SENHA_PADRAO = "postgres";

    public static Connection obter() throws SQLException {
        return DriverManager.getConnection(
                configuracao("db.url", "DB_URL", URL_PADRAO),
                configuracao("db.usuario", "DB_USUARIO", USUARIO_PADRAO),
                configuracao("db.senha", "DB_SENHA", SENHA_PADRAO));
    }

    private static String configuracao(String propriedade, String variavel, String padrao) {
        String valor = System.getProperty(propriedade);
        if (valor == null || valor.isBlank()) {
            valor = System.getenv(variavel);
        }
        return valor == null || valor.isBlank() ? padrao : valor;
    }
}
