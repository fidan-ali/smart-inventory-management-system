package com.inventory.management.common;

import com.inventory.management.common.exception.BusinessRuleException;
import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.common.unit.UnitConverter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnitConverterTest {

    @ParameterizedTest
    @CsvSource({
            "1,    KG, G,   1000",
            "1000, G,  KG,  1",
            "18,   G,  KG,  0.018",
            "1,    L,  ML,  1000",
            "200,  ML, L,   0.2",
            "2.5,  KG, KG,  2.5",
            "7,    PCS, PCS, 7",
            "0.5,  L,  ML,  500"
    })
    void convertsWithinTheSameDimensionExactly(String qty, MeasurementUnit from, MeasurementUnit to, String expected) {
        assertThat(UnitConverter.convert(new BigDecimal(qty), from, to)).isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"G, ML", "KG, L", "ML, PCS", "PCS, G", "L, KG"})
    void rejectsIncompatibleUnits(MeasurementUnit from, MeasurementUnit to) {
        assertThatThrownBy(() -> UnitConverter.convert(BigDecimal.ONE, from, to))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Incompatible units");
    }

    @Test
    void rejectsConversionsThatWouldLosePrecision() {
        // 0.00001 kg = 0.01 g is fine, but 1 g = 0.001 kg and 0.1 g = 0.0001 kg are representable;
        // 0.01 g = 0.00001 kg needs 5 decimals, more than the 4 that are stored
        assertThat(UnitConverter.convert(new BigDecimal("0.1"), MeasurementUnit.G, MeasurementUnit.KG))
                .isEqualByComparingTo("0.0001");
        assertThatThrownBy(() -> UnitConverter.convert(new BigDecimal("0.01"), MeasurementUnit.G, MeasurementUnit.KG))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("cannot be represented");
    }

    @Test
    void avoidsFloatingPointDrift() {
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < 10; i++) {
            total = total.add(UnitConverter.convert(new BigDecimal("0.1"), MeasurementUnit.G, MeasurementUnit.KG));
        }
        assertThat(total).isEqualByComparingTo("0.001");
    }

    @Test
    void parsesSymbolsAndNamesCaseInsensitively() {
        assertThat(MeasurementUnit.fromValue("kg")).isEqualTo(MeasurementUnit.KG);
        assertThat(MeasurementUnit.fromValue("L")).isEqualTo(MeasurementUnit.L);
        assertThat(MeasurementUnit.fromValue("l")).isEqualTo(MeasurementUnit.L);
        assertThat(MeasurementUnit.fromValue(" PCS ")).isEqualTo(MeasurementUnit.PCS);
        assertThatThrownBy(() -> MeasurementUnit.fromValue("oz")).isInstanceOf(IllegalArgumentException.class);
    }
}
