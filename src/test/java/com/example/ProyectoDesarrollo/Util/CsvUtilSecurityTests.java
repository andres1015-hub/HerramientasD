package com.example.ProyectoDesarrollo.Util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvUtilSecurityTests {

    @Test
    void escapaFormulasCsvConPrefijosDirectos() {
        assertTrue(CsvUtil.fila("=1+1").startsWith("'=1+1"));
        assertTrue(CsvUtil.fila("+1+1").startsWith("'+1+1"));
        assertTrue(CsvUtil.fila("@SUM(A1:A2)").startsWith("'@SUM"));
    }

    @Test
    void escapaFormulasCsvAunqueTenganEspaciosAntes() {
        assertTrue(CsvUtil.fila("  =1+1").startsWith("'  =1+1"));
        assertTrue(CsvUtil.fila("\t@SUM(A1:A2)").startsWith("'\t@SUM"));
    }

    @Test
    void conservaTextoQueNoEsFormula() {
        assertTrue(CsvUtil.fila("Producto").startsWith("Producto"));
    }
}
