"""Automatically stage, commit, and push changes to the private GitHub repository.

Usage:
    python tools/git_autopush.py ["commit message"]
"""
import os
import shutil
import subprocess
import sys
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def find_git():
    found = shutil.which("git")
    if found:
        return found
    local = os.environ.get("LOCALAPPDATA", "")
    candidates = [
        Path(local) / "Programs" / "Git" / "cmd" / "git.exe",
        Path(r"C:\Program Files\Git\cmd\git.exe"),
        Path(r"C:\Program Files (x86)\Git\cmd\git.exe"),
    ]
    for c in candidates:
        if c.exists():
            return str(c)
    return None


def run(git, args, check=False):
    cmd = [git] + list(args)
    res = subprocess.run(cmd, cwd=str(ROOT), capture_output=True, text=True)
    if check and res.returncode != 0:
        print(f"git {' '.join(args)} failed:\n{res.stderr}", file=sys.stderr)
        sys.exit(res.returncode)
    return res


def main():
    git = find_git()
    if not git:
        print("git executable not found", file=sys.stderr)
        return 1

    msg = sys.argv[1] if len(sys.argv) > 1 else f"Update {datetime.now().strftime('%Y-%m-%d %H:%M')}"

    # Stage all changes
    run(git, ["add", "-A"], check=True)

    # Check if there are changes to commit
    diff = run(git, ["diff", "--cached", "--quiet"])
    if diff.returncode == 0:
        print("Working tree clean; nothing to commit.")
        return 0

    print(f"Committing: {msg}")
    run(git, ["commit", "-m", msg], check=True)

    print("Pushing to private GitHub remote...")
    push = run(git, ["push", "origin", "main"])
    if push.returncode != 0:
        # Try pushing current branch
        branch_res = run(git, ["branch", "--show-current"])
        branch = branch_res.stdout.strip() or "main"
        push = run(git, ["push", "-u", "origin", branch], check=True)

    print("Successfully pushed to GitHub.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
