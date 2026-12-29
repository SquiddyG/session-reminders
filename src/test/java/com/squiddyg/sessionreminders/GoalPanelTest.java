package com.squiddyg.sessionreminders;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

public class GoalPanelTest
{
	private static final class Actions implements GoalPanel.Actions
	{
		String saved;
		String ticked;
		public void save(String p, String t, String s, boolean login) { saved = p + ":" + t + ":" + s + ":" + login; }
		public void tick(String p, long r, int i, boolean done) { ticked = p + ":" + r + ":" + i + ":" + done; }
		public void clear(String p) {}
		public void toggleReminder(String p) {}
	}

	@Test
	public void savesValidatedGoalAndTicksTheDisplayedSnapshot() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			Actions actions = new Actions();
			GoalPanel panel = new GoalPanel(actions);
			JButton save = find(panel, JButton.class).stream().filter(b -> b.getText().equals("Save goal")).findFirst().get();
			assertFalse(save.isEnabled());
			panel.showState("account-A", new GoalState(), false, 1, actions);
			find(panel, JTextField.class).get(0).setText("Get drop");
			find(panel, JTextArea.class).get(0).setText("Train skill\nDo quest");
			assertTrue(save.isEnabled());
			save.doClick();
			assertEquals("account-A:Get drop:Train skill\nDo quest:true", actions.saved);
			GoalState goal = new GoalState();
			goal.update("Get drop", "Train skill\nDo quest", true);
			panel.showState("account-A", goal, true, 5, actions);
			find(panel, JCheckBox.class).stream().filter(c -> "Mark step 1 complete".equals(c.getToolTipText())).findFirst().get().doClick();
			assertEquals("account-A:5:0:true", actions.ticked);
			panel.showState("account-B", new GoalState(), false, 6, actions);
			assertEquals("", find(panel, JTextField.class).get(0).getText());
			assertFalse(save.isEnabled());
		});
	}

	@Test
	public void tickingProgressDoesNotOverwriteAnUnsavedEdit() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			Actions actions = new Actions();
			GoalPanel panel = new GoalPanel(actions);
			GoalState goal = new GoalState();
			goal.update("Goal", "First\nSecond", true);
			panel.showState("account-A", goal, true, 1, actions);
			JTextField title = find(panel, JTextField.class).get(0);
			title.setText("Unsaved edit");
			goal.setDone(0, true);
			panel.showState("account-A", goal, true, 1, actions);
			assertEquals("Unsaved edit", title.getText());
		});
	}

	private static <T> List<T> find(Container parent, Class<T> type)
	{
		List<T> found = new ArrayList<>();
		for (Component child : parent.getComponents())
		{
			if (type.isInstance(child)) { found.add(type.cast(child)); }
			if (child instanceof Container) { found.addAll(find((Container) child, type)); }
		}
		return found;
	}
}
