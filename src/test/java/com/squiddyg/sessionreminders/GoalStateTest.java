package com.squiddyg.sessionreminders;

import com.google.gson.Gson;
import org.junit.Test;
import static org.junit.Assert.*;

public class GoalStateTest
{
	@Test
	public void oldChecklistsGainStableIdsWithoutLosingTicks()
	{
		Gson gson = new Gson();
		GoalState goal = gson.fromJson("{\"title\":\"Goal\",\"steps\":[{\"text\":\"First\",\"done\":true},{\"text\":\"Second\",\"done\":false}]}", GoalState.class);
		goal.restore();
		String id = goal.stepId(0);
		assertNotNull(id);
		assertTrue(goal.completedIds().contains(id));
		goal.update("Renamed", "Second\nFirst", true);
		assertEquals(id, goal.stepId(1));
		GoalState restored = gson.fromJson(gson.toJson(goal), GoalState.class);
		restored.restore();
		assertEquals(id, restored.stepId(1));
		assertEquals(id, restored.copy().stepId(1));
	}

	@Test
	public void manualTicksAdvanceToFirstUnfinishedStepAndCanBeUndone()
	{
		GoalState goal = new GoalState();
		goal.update("Get the drop", "60 Thieving\n60 Herblore\nDo quest\nGet drop", true);
		assertEquals(0, goal.currentIndex());
		assertTrue(goal.reminder().contains("Step 1 of 4: 60 Thieving"));
		goal.setDone(0, true);
		assertEquals(1, goal.currentIndex());
		goal.setDone(2, true);
		assertEquals(1, goal.currentIndex());
		goal.setDone(1, true);
		goal.setDone(3, true);
		assertEquals(-1, goal.currentIndex());
		assertNull(goal.reminder());
		goal.setDone(0, false);
		assertEquals(0, goal.currentIndex());
	}

	@Test
	public void editingAndReorderingRetainsTicksForUnchangedSteps()
	{
		GoalState goal = new GoalState();
		goal.update("Goal", "First\nSecond", true);
		goal.setDone(0, true);
		goal.update("Renamed goal", "Second\nFirst\nThird", false);
		assertFalse(goal.getSteps().get(0).isDone());
		assertTrue(goal.getSteps().get(1).isDone());
		assertFalse(goal.getSteps().get(2).isDone());
		assertFalse(goal.isRemindOnLogin());
		goal.update("Goal", "Changed first\nSecond", true);
		assertFalse(goal.getSteps().get(0).isDone());
	}

	@Test
	public void duplicateStepTextsKeepSeparateCompletionStates()
	{
		GoalState goal = new GoalState();
		goal.update("Goal", "Bank\nBank", true);
		goal.setDone(0, true);
		goal.update("Goal", "Bank\nBank\nBank", true);
		assertTrue(goal.getSteps().get(0).isDone());
		assertFalse(goal.getSteps().get(1).isDone());
		assertFalse(goal.getSteps().get(2).isDone());
	}

	@Test
	public void savedProgressAndPreferenceSurviveRestart()
	{
		GoalState original = new GoalState();
		original.update("  Get drop  ", "First\n\n  Second  ", false);
		original.setDone(0, true);
		Gson gson = new Gson();
		GoalState restored = gson.fromJson(gson.toJson(original), GoalState.class);
		restored.restore();
		assertEquals("Get drop", restored.getTitle());
		assertEquals("Second", restored.getSteps().get(1).getText());
		assertEquals(1, restored.currentIndex());
		assertFalse(restored.isRemindOnLogin());
	}

	@Test
	public void invalidEditsLeaveTheSavedGoalUntouched()
	{
		GoalState goal = new GoalState();
		goal.update("Keep me", "First", true);
		String[] badSteps = {"", "x".repeat(241), "step\n".repeat(21)};
		for (String bad : badSteps)
		{
			assertThrows(IllegalArgumentException.class, () -> goal.update("New title", bad, false));
			assertEquals("Keep me", goal.getTitle());
			assertEquals("First", goal.getSteps().get(0).getText());
		}
		assertThrows(IllegalArgumentException.class, () -> goal.update("", "First", true));
		assertThrows(IllegalArgumentException.class, () -> goal.update("x".repeat(81), "First", true));
	}

	@Test
	public void damagedSavedGoalsDoNotBreakThePanel()
	{
		String[] damaged = {"{}", "{\"title\":\"Goal\",\"steps\":null}",
			"{\"title\":\"Goal\",\"steps\":[null]}",
			"{\"title\":\"Goal\",\"steps\":[{\"text\":null}]}"};
		for (String data : damaged)
		{
			GoalState restored = new Gson().fromJson(data, GoalState.class);
			restored.restore();
			assertFalse(restored.hasGoal());
			assertNull(restored.reminder());
		}
	}

	@Test
	public void snapshotsAreIndependentAndClearingRemovesAllSteps()
	{
		GoalState goal = new GoalState();
		goal.update("Goal", "First", true);
		GoalState snapshot = goal.copy();
		goal.setDone(0, true);
		assertFalse(snapshot.getSteps().get(0).isDone());
		goal.clear();
		assertFalse(goal.hasGoal());
		assertEquals("", goal.getTitle());
	}
}
