//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import net.minecraft.gametest.framework.GameTestAssertException;


/**
 * Assertions for hand-written game tests. Each throws GameTestAssertException, which fails the test.
 */
public final class Checks
{
    private Checks()
    {
    }


    public static void assertTrue(boolean condition, String message)
    {
        if (!condition)
        {
            throw new GameTestAssertException(message);
        }
    }


    public static void assertFalse(boolean condition, String message)
    {
        assertTrue(!condition, message);
    }


    public static void assertEquals(long expected, long actual, String what)
    {
        if (expected != actual)
        {
            throw new GameTestAssertException("Expected " + what + " to be " + expected + ", but was " + actual);
        }
    }


    /**
     * Runs code and fails the test with given message and the exception if it throws.
     */
    public static void assertNoThrow(Runnable runnable, String message)
    {
        try
        {
            runnable.run();
        }
        catch (RuntimeException exception)
        {
            throw new GameTestAssertException(message + ": " + exception);
        }
    }
}
