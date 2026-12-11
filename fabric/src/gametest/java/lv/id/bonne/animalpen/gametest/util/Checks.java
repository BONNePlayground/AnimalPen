//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.network.chat.Component;


/**
 * Assertions for hand-written game tests. Each throws GameTestAssertException, which fails the test.
 */
public final class Checks
{
    private Checks()
    {
    }


    /**
     * The exception that fails a test with the given message.
     */
    public static GameTestAssertException failure(String message)
    {
        return new GameTestAssertException(Component.literal(message), 0);
    }


    public static void assertTrue(boolean condition, String message)
    {
        if (!condition)
        {
            throw failure(message);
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
            throw failure("Expected " + what + " to be " + expected + ", but was " + actual);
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
            throw failure(message + ": " + exception);
        }
    }
}
