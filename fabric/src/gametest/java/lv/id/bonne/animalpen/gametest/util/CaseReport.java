//
// Created by BONNe
// Copyright - 2026
//


package lv.id.bonne.animalpen.gametest.util;


import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;


/**
 * Collects results of many checks in one game test, so one broken interaction does not hide the others.
 */
public final class CaseReport
{
    public CaseReport(String subject)
    {
        this.subject = subject;
    }


    public void fail(String message)
    {
        this.failures.add(message);
    }


    public void skip(String message)
    {
        this.skipped.add(message);
    }


    public void passed()
    {
        this.passed++;
    }


    public void check(boolean condition, Supplier<String> message)
    {
        if (!condition)
        {
            this.failures.add(message.get());
        }
    }


    /**
     * Runs the case and records any exception it throws as failure.
     */
    public void guarded(String caseName, Runnable runnable)
    {
        try
        {
            runnable.run();
        }
        catch (RuntimeException exception)
        {
            LOGGER.error("[{}] {} threw an exception", this.subject, caseName, exception);
            this.failures.add(caseName + ": threw " + exception);
        }
    }


    /**
     * Logs the results and completes the game test. Throws if any check failed.
     */
    public void finish(GameTestHelper helper)
    {
        this.skipped.forEach(message -> LOGGER.info("[{}] skipped: {}", this.subject, message));

        if (this.failures.isEmpty())
        {
            LOGGER.info("[{}] {} case(s) passed, {} skipped", this.subject, this.passed, this.skipped.size());
            helper.succeed();
        }
        else
        {
            this.failures.forEach(message -> LOGGER.error("[{}] {}", this.subject, message));

            throw new GameTestAssertException(this.subject + ": " + this.failures.size() + " problem(s): " +
                String.join(" | ", this.failures));
        }
    }


    private static final Logger LOGGER = LogUtils.getLogger();

    private final String subject;

    private final List<String> failures = new ArrayList<>();

    private final List<String> skipped = new ArrayList<>();

    private int passed;
}
