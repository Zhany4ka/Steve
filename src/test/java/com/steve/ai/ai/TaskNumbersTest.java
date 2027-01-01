package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TaskNumbersTest {

    @Test
    void acceptsIntegralNumbers() {
        assertEquals(8, TaskNumbers.asInt(8));
        assertEquals(8, TaskNumbers.asInt(8L));
        assertEquals(-3, TaskNumbers.asInt((short) -3));
        assertEquals(9, TaskNumbers.asInt(9.0));
        assertEquals(9, TaskNumbers.asInt(9.0f));
        assertEquals(0, TaskNumbers.asInt(0));
    }

    @Test
    void rejectsFractionalAndNonFiniteNumbers() {
        assertNull(TaskNumbers.asInt(1.5));
        assertNull(TaskNumbers.asInt(8.0000001));
        assertNull(TaskNumbers.asInt(Double.NaN));
        assertNull(TaskNumbers.asInt(Double.POSITIVE_INFINITY));
        assertNull(TaskNumbers.asInt(Float.NEGATIVE_INFINITY));
    }

    @Test
    void rejectsOutOfRangeNumbers() {
        assertNull(TaskNumbers.asInt(Integer.MAX_VALUE + 1L));
        assertNull(TaskNumbers.asInt(Integer.MIN_VALUE - 1L));
        assertNull(TaskNumbers.asInt(1e30));
        assertNull(TaskNumbers.asInt(new BigInteger("999999999999999999999999")));
    }

    @Test
    void acceptsBoundaryIntegers() {
        assertEquals(Integer.MAX_VALUE, TaskNumbers.asInt(Integer.MAX_VALUE));
        assertEquals(Integer.MIN_VALUE, TaskNumbers.asInt(Integer.MIN_VALUE));
        assertEquals(Integer.MAX_VALUE, TaskNumbers.asInt((long) Integer.MAX_VALUE));
        assertEquals(Integer.MIN_VALUE, TaskNumbers.asInt((long) Integer.MIN_VALUE));
    }

    @Test
    void parsesTrimmedDecimalStrings() {
        assertEquals(8, TaskNumbers.asInt("8"));
        assertEquals(8, TaskNumbers.asInt(" 8 "));
        assertEquals(8, TaskNumbers.asInt("8.0"));
        assertEquals(-12, TaskNumbers.asInt("-12"));
        assertEquals(100, TaskNumbers.asInt("1e2"));
        assertEquals(1, TaskNumbers.asInt("+1"));
    }

    @Test
    void rejectsMalformedStrings() {
        assertNull(TaskNumbers.asInt(""));
        assertNull(TaskNumbers.asInt("   "));
        assertNull(TaskNumbers.asInt("8.5"));
        assertNull(TaskNumbers.asInt("eight"));
        assertNull(TaskNumbers.asInt("99999999999999999999"));
        assertNull(TaskNumbers.asInt("0x10"));
        assertNull(TaskNumbers.asInt("NaN"));
        assertNull(TaskNumbers.asInt("Infinity"));
    }

    @Test
    void rejectsNonNumericTypes() {
        assertNull(TaskNumbers.asInt(null));
        assertNull(TaskNumbers.asInt(true));
        assertNull(TaskNumbers.asInt(List.of(1, 2)));
        assertNull(TaskNumbers.asInt(Map.of("value", 1)));
        assertNull(TaskNumbers.asInt(new Object()));
    }
}
