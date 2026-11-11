# Assistant memory

## Server announcements after changes

- After implementing or changing a server feature, verify that the relevant
  script loads successfully before announcing it.
- When the change works, announce it to the Minecraft server with a `tellraw`
  message sent from the console.
- Use a clear assistant identity in the message, for example:
  `&8[&bCopilot&8]`
- The announcement should briefly explain what was added or changed.
- Do not announce a feature as working when the reload or validation reported
  errors.
- For larger changes, mention the affected command or GUI entry so players
  know where to find it.
- Every change announcement uses exactly 10 chat lines: a gray separator at
  the beginning, eight light-gray message lines, and a gray separator at the
  end. The assistant name is gold on the first message line. Empty message
  lines are filled with blank lines when the announcement has fewer than eight
  lines.
- Use `/assistant-announce <text>` for server announcements. The command
  creates the header, eight 53-character content lines, and footer
  automatically, filling unused lines with blanks. Keep the supplied text
  within 424 characters.

## Current script modules

- `pvp-settings.sk`: global PvP restriction modes and protection messages.
- `pvp-choice.sk`: mutual personal PvP opt-in and admin status management.
- `settings.sk`: categorized `/settings` chest GUI.
- `name-colors.sk`: personal Minecraft team-name colors.
- `groups.sk`: player groups with invitations and membership management.
