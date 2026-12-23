# Continue Arthix with Claude Code on your PC

All the code, history, tests and build setup live in your GitHub repo:
https://github.com/HarikrishnaRao14/finance-tracker
Nothing is stored only in the chat. Claude Code reads `CLAUDE.md` automatically, so it starts each
session already knowing the project, the rules and how you like to work.

## One-time setup
1. **Install Git:** https://git-scm.com/downloads (on Windows, "Git for Windows").
2. **Install Claude Code:**
   - Windows (PowerShell): `irm https://claude.ai/install.ps1 | iex`
   - Mac: `curl -fsSL https://claude.ai/install.sh | bash`
   - Or use the **Claude desktop app** (Code tab) if you prefer no terminal.
   It needs a paid Claude plan (Pro or higher). Run `claude` once and sign in.
3. **Get the project:**
   ```
   cd Documents
   git clone https://github.com/HarikrishnaRao14/finance-tracker
   cd finance-tracker
   claude
   ```
4. **Optional, for building on your PC:** install **Android Studio** (it brings Java 17 and the Android
   SDK). Without it you can still work: every push is built and tested on GitHub automatically.
5. **Optional:** install the GitHub CLI (`gh`) and run `gh auth login`, so Claude Code can check builds,
   download screenshots and make releases for you.

## Good first messages to Claude Code
- "Read CLAUDE.md and docs/ROADMAP.md and tell me the status in simple English."
- "Here is an SMS the app reads wrong: … Add a test and fix it." (mask account numbers: XX719)
- "Start the household feature from docs/ROADMAP.md. Explain the plan step by step first."
- "Push, wait for CI, show me the screenshots, then release it."

## Where things are
| You want to change | Look in |
|---|---|
| How SMS are read | `app/src/main/java/.../sms/SmsParser.kt` (+ tests in `app/src/test/.../sms/`) |
| Spending/balance maths | `domain/` and `ui/Display.kt` |
| A screen | `ui/home`, `ui/spends`, `ui/analysis`, `ui/bills`, `ui/settings` |
| Build and release | `.github/workflows/ci.yml` |
| Plans and known issues | `docs/ROADMAP.md` |
