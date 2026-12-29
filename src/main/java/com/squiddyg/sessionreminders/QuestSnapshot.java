package com.squiddyg.sessionreminders;

import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;

/** Called on the client thread after a game tick, outside var-change callbacks. */
final class QuestSnapshot
{
	static Map<String, Boolean> read(Client client)
	{
		Map<String, Boolean> states = new LinkedHashMap<>();
		try
		{
			for (Quest quest : Quest.values())
			{
				states.put(quest.getName(), quest.getState(client) == QuestState.FINISHED);
			}
		}
		catch (RuntimeException notReady)
		{
			// Never feed a partial or fabricated unfinished snapshot into the tracker.
			return null;
		}
		return states;
	}
}
