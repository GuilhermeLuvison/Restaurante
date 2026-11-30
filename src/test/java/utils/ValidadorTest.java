package utils;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ValidadorTest {

    // ---------- validarNome ----------
    @Test
    @DisplayName("Nome preenchido é aceito")
    void nomePreenchidoEAceito() {
        assertDoesNotThrow(() -> Validador.validarNome("Ana Beatriz"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "     "})
    @DisplayName("Nome vazio ou só com espaços é recusado")
    void nomeEmBrancoERecusado(String nome) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Validador.validarNome(nome));
        assertEquals("Nome inválido: não pode ficar em branco!", e.getMessage());
    }

    @Test
    @DisplayName("Nome null é recusado")
    void nomeNullERecusado() {
        assertThrows(IllegalArgumentException.class, () -> Validador.validarNome(null));
    }

    // ---------- validarCodigoCliente ----------
    @Test
    @DisplayName("Código de cliente 1 (borda) é aceito")
    void codigoClienteUmEAceito() {
        assertDoesNotThrow(() -> Validador.validarCodigoCliente(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -100})
    @DisplayName("Código de cliente 0 (borda) ou negativo é recusado")
    void codigoClienteZeroOuNegativoERecusado(int codigo) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Validador.validarCodigoCliente(codigo));
        assertEquals("Selecione um cliente válido.", e.getMessage());
    }

    // ---------- validarMesa ----------
    @ParameterizedTest
    @ValueSource(ints = {1, 10, 999})
    @DisplayName("Mesa a partir de 1 é aceita")
    void mesaPositivaEAceita(int mesa) {
        assertDoesNotThrow(() -> Validador.validarMesa(mesa));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("Mesa 0 (borda) ou negativa é recusada")
    void mesaZeroOuNegativaERecusada(int mesa) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Validador.validarMesa(mesa));
        assertEquals("Número da mesa inválido: não pode ser negativo ou igual a 0!", e.getMessage());
    }

    // ---------- validarQuantidadePessoas ----------
    @ParameterizedTest
    @ValueSource(ints = {1, 6, 50})
    @DisplayName("Quantidade de pessoas a partir de 1 é aceita")
    void quantidadePositivaEAceita(int quantidade) {
        assertDoesNotThrow(() -> Validador.validarQuantidadePessoas(quantidade));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3})
    @DisplayName("Quantidade 0 (borda) ou negativa é recusada")
    void quantidadeZeroOuNegativaERecusada(int quantidade) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Validador.validarQuantidadePessoas(quantidade));
        assertEquals("Quantidade de pessoas inválida: não pode ser negativo ou igual a 0!", e.getMessage());
    }
}
