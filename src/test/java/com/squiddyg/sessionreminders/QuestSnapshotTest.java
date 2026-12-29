package com.squiddyg.sessionreminders;

import java.lang.reflect.Proxy;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.*;

public class QuestSnapshotTest
{
	@Test
	public void usesRuneliteQuestStatesAndSpecificNames()
	{
		int[] stack = new int[1];
		Client client = (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
			(proxy, method, args) ->
			{
				if (method.getName().equals("runScript"))
				{
					Object[] scriptArgs = (Object[]) args[0];
					int questId = (Integer) scriptArgs[1];
					stack[0] = questId == Quest.COOKS_ASSISTANT.getId() ? 2 : 1;
					return null;
				}
				if (method.getName().equals("getIntStack")) { return stack; }
				throw new AssertionError("Unexpected API call: " + method.getName());
			});
		Map<String, Boolean> states = QuestSnapshot.read(client);
		assertNotNull(states);
		assertEquals(Quest.values().length, states.size());
		assertEquals(Boolean.TRUE, states.get("Cook's Assistant"));
		assertEquals(Boolean.FALSE, states.get("Dragon Slayer I"));
	}

	@Test
	public void unavailableGameDataReturnsNoSnapshotInsteadOfUnfinishedQuests()
	{
		Client client = (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
			(proxy, method, args) -> { throw new IllegalStateException("Data not ready"); });
		assertNull(QuestSnapshot.read(client));
	}
}
