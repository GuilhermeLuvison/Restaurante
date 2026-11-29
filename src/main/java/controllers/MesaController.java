/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package controllers;

import dao.MesaDao;
import dao.MesaDaoJdbc;
import database.SqlState;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import models.Mesa;
import org.apache.commons.validator.GenericValidator;
import utils.Formatador;
import utils.Validador;

/**
 *
 * @author Guilherme Luvison
 */
public class MesaController {

    private static final String STATUS_DISPONIVEL = "Disponível";

    private final MesaDao mesaDao;

    public MesaController() {
        this(new MesaDaoJdbc());
    }

    public MesaController(MesaDao mesaDao) {
        this.mesaDao = mesaDao;
    }

    // Cadastro manual: registra a mesa como Disponível na data. Reservas e Pedidos criam seus próprios registros automaticamente
    public void cadastrar(int numero, String dataMesa) throws SQLException {
        Validador.validarMesa(numero);
        validarDataMesa(dataMesa);
        Mesa mesa = new Mesa(numero, dataMesa);
        try {
            mesaDao.cadastrar(mesa);
        } catch (SQLException e) {
            if (SqlState.UNIQUE_VIOLATION.equals(e.getSQLState())) {
                throw new IllegalArgumentException("A mesa " + numero + " já está registrada em " + dataMesa + ".");
            }
            throw e;
        }
    }

    public List<Mesa> listar() throws SQLException {
        return mesaDao.listar();
    }

    // Busca única: com "/" procura por data (completa ou parcial), só com dígitos procura por número da mesa, o resto procura por status
    public List<Mesa> buscar(String termo) throws SQLException {
        if (GenericValidator.isBlankOrNull(termo)) {
            return mesaDao.listar();
        }
        termo = termo.trim();
        if (termo.contains("/")) {
            return mesaDao.buscarPorData(termo);
        }
        if (termo.matches("\\d+")) {
            try {
                return mesaDao.buscarPorNumero(Integer.parseInt(termo));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Número de mesa inválido.");
            }
        }
        return mesaDao.buscarPorStatus(termo);
    }

    public void atualizar(int codigo, int novoNumero, String novaDataMesa) throws SQLException {
        Validador.validarMesa(novoNumero);
        validarDataMesa(novaDataMesa);
        exigirDisponivel(codigo, "alterada");
        Mesa mesa = new Mesa(novoNumero, novaDataMesa);
        mesa.setCodigo(codigo);
        try {
            if (!mesaDao.atualizar(mesa)) {
                throw new IllegalArgumentException("Nenhuma mesa disponível encontrada com o Código " + codigo + ".");
            }
        } catch (SQLException e) {
            if (SqlState.UNIQUE_VIOLATION.equals(e.getSQLState())) {
                throw new IllegalArgumentException("A mesa " + novoNumero + " já está registrada em " + novaDataMesa + ".");
            }
            throw e;
        }
    }

    public void remover(int codigo) throws SQLException {
        exigirDisponivel(codigo, "removida");
        if (!mesaDao.remover(codigo)) {
            throw new IllegalArgumentException("Nenhuma mesa disponível encontrada com o Código " + codigo + ".");
        }
    }

    // Mesa Reservada/Ocupada só muda pela Reserva ou Pedido que a ocupa. Aqui só se explica o motivo ao usuário (o DAO também protege)
    private void exigirDisponivel(int codigo, String acao) throws SQLException {
        Mesa mesa = mesaDao.buscarPorCodigo(codigo);
        if (mesa == null) {
            throw new IllegalArgumentException("Nenhuma mesa encontrada com o Código " + codigo + ".");
        }
        if (!STATUS_DISPONIVEL.equals(mesa.getStatus())) {
            throw new IllegalArgumentException("A mesa " + mesa.getNumero() + " está " + mesa.getStatus() + " em " + mesa.getDataMesa()
                    + " e não pode ser " + acao + " por aqui. Altere ou cancele a reserva/pedido vinculado.");
        }
    }

    private void validarDataMesa(String dataMesa) {
        if (GenericValidator.isBlankOrNull(dataMesa)) {
            throw new IllegalArgumentException("Data da Mesa inválida: não pode ficar em branco!");
        }
        try {
            LocalDate.parse(dataMesa, Formatador.FORMATO_DATA);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data da Mesa inválida: use o formato DD/MM/YYYY!");
        }
    }
}
