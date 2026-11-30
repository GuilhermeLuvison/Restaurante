package utils;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConversorCamposTest {

    // ---------- converterPreco ----------
    @ParameterizedTest
    @CsvSource({"'12.50', 12.5", "'12,50', 12.5", "0, 0.0", "0.01, 0.01", "1000, 1000.0"})
    @DisplayName("Preço com ponto ou vírgula vira double")
    void precoValidoViraDouble(String texto, double esperado) {
        assertEquals(esperado, ConversorCampos.converterPreco(texto), 0.001);
    }

    @Test
    @DisplayName("Preço negativo é convertido (quem recusa é o controller)")
    void precoNegativoEConvertido() {
        assertEquals(-5.0, ConversorCampos.converterPreco("-5"), 0.001);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "", "12,3,4", "R$ 10"})
    @DisplayName("Preço que não é número lança exceção com mensagem clara")
    void precoInvalidoLancaExcecao(String texto) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConversorCampos.converterPreco(texto));
        assertEquals("Preço inválido: digite um número (formato XX.XX).", e.getMessage());
    }

    // ---------- converterInteiro ----------
    @ParameterizedTest
    @CsvSource({"5, 5", "0, 0", "-3, -3", "100, 100"})
    @DisplayName("Inteiro válido é convertido")
    void inteiroValidoEConvertido(String texto, int esperado) {
        assertEquals(esperado, ConversorCampos.converterInteiro(texto, "Quantidade"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "", "2.5", "2,5"})
    @DisplayName("Inteiro inválido cita o nome do campo na mensagem")
    void inteiroInvalidoCitaOCampo(String texto) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConversorCampos.converterInteiro(texto, "Mesa"));
        assertEquals("Mesa inválida: digite um número.", e.getMessage());
    }
}
