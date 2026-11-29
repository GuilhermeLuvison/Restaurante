/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package dao;

import java.sql.SQLException;
import java.util.List;
import models.Mesa;

/**
 *
 * @author Guilherme Luvison
 */
public interface MesaDao {

    void cadastrar(Mesa mesa) throws SQLException;

    List<Mesa> listar() throws SQLException;

    Mesa buscarPorCodigo(int codigo) throws SQLException;

    List<Mesa> buscarPorData(String termo) throws SQLException;

    List<Mesa> buscarPorNumero(int numero) throws SQLException;

    List<Mesa> buscarPorStatus(String termo) throws SQLException;

    boolean atualizar(Mesa mesa) throws SQLException;

    boolean remover(int codigo) throws SQLException;
}
