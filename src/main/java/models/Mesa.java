/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package models;

/**
 *
 * @author Guilherme Luvison
 */
public class Mesa {

    private int codigo;
    private int numero;
    private String dataMesa;
    private String status;
    private Integer codigoReserva; // Opcional: reserva que bloqueia a mesa nesta data
    private Integer codigoPedido; // Opcional: pedido que ocupa a mesa nesta data
    private String nomeCliente; // Exibição (JOIN com clientes, via pedido ou reserva)

    public Mesa(int numero, String dataMesa) {
        this.numero = numero;
        this.dataMesa = dataMesa;
    }

    public Mesa() {
    }

    public int getCodigo() {
        return codigo;
    }

    public void setCodigo(int codigo) {
        this.codigo = codigo;
    }

    public int getNumero() {
        return numero;
    }

    public void setNumero(int numero) {
        this.numero = numero;
    }

    public String getDataMesa() {
        return dataMesa;
    }

    public void setDataMesa(String dataMesa) {
        this.dataMesa = dataMesa;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getCodigoReserva() {
        return codigoReserva;
    }

    public void setCodigoReserva(Integer codigoReserva) {
        this.codigoReserva = codigoReserva;
    }

    public Integer getCodigoPedido() {
        return codigoPedido;
    }

    public void setCodigoPedido(Integer codigoPedido) {
        this.codigoPedido = codigoPedido;
    }

    public String getNomeCliente() {
        return nomeCliente;
    }

    public void setNomeCliente(String nomeCliente) {
        this.nomeCliente = nomeCliente;
    }

    // Método para mostrar número e data da mesa ocupada/reservada
    @Override
    public String toString() {
        return "Mesa " + numero + " - " + dataMesa;
    }
}
