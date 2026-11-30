# FastHarvest

A lightweight plugin for fast tree chopping and vein mining while sneaking (**Sneak**), featuring rapid leaf decay and automatic inventory pickup for logs and ores.

## Compatibility
* **Minecraft:** `1.20.x`, `1.21.x`, `26.1.x`, `26.2`, `26.3`
* **Platforms:** Bukkit, Spigot, Paper, Purpur

## Commands & Permissions
* `/fh toggle` (`fastharvest.use`, enabled by default for all players) — Toggle fast harvesting on or off for yourself.
* `/fh reload` (`fastharvest.admin`, OP by default) — Reload `config.yml`.

## How to Build the `.jar` with GitHub Actions
1. Extract the `.zip` file and upload all files and folders inside to your GitHub repository (keeping `.github/workflows/build.yml` in the root directory).
2. Go to the **Actions** tab on GitHub and select the **Build FastHarvest JAR** workflow.
3. Once the build finishes (green checkmark), scroll down to **Artifacts** and download **FastHarvest-1.0.0** to get the `.jar` file.
