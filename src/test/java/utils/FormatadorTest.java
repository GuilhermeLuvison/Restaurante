package utils;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FormatadorTest {

    @Test
    @DisplayName("Data do banco vira dd/MM/yyyy")
    void formataData() {
        assertEquals("02/10/2026", Formatador.formatarData(java.sql.Date.valueOf("2026-10-02")));
    }

    @Test
    @DisplayName("Data null vira texto vazio")
    void dataNullViraVazio() {
        assertEquals("", Formatador.formatarData(null));
    }

    @Test
    @DisplayName("Data e hora do banco viram dd/MM/yyyy HH:mm")
    void formataDataHora() {
        assertEquals("02/10/2026 19:30", Formatador.formatarDataHora(Timestamp.valueOf("2026-10-02 19:30:00")));
    }

    @Test
    @DisplayName("Data e hora null viram texto vazio")
    void dataHoraNullViraVazio() {
        assertEquals("", Formatador.formatarDataHora(null));
    }

    @Test
    @DisplayName("Texto dd/MM/yyyy é lido como a data certa")
    void leDataValida() {
        assertEquals(LocalDate.of(2024, 2, 29), LocalDate.parse("29/02/2024", Formatador.FORMATO_DATA));
    }

    // Teste de regressão: antes da correção, 31/02/2000 era lido como 29/02/2000 e salvo no banco sem aviso
    @ParameterizedTest
    @ValueSource(strings = {"31/02/2000", "30/02/2000", "31/04/2026", "29/02/2023"})
    @DisplayName("Regressão: data que não existe no calendário é recusada, não ajustada")
    void dataInexistenteERecusada(String texto) {
        assertThrows(DateTimeParseException.class, () -> LocalDate.parse(texto, Formatador.FORMATO_DATA));
    }
}
