---
sidebar_position: 3
title: Creating a project
---

# Creating a project

1. Click `New project...`
2. Select a folder containing your sample files as `Sample Directory`
3. Change `Project name` if you would like
4. Select a labeler, see [Choosing a labeler](./choosing-a-labeler.md) for which labeler to use
5. Select a way that your project is created. `Default` is suitable for most cases
6. If you want to import a single file as input, select `File` and set the file path. This option is not allowed with
   some labelers
7. If you want to generate templates with a plugin, select `Template generator` and set up the plugin
8. Click `Finish` and start editing
9. Click `Export` in the menu to get the edited label file

There are more settings folded as `Advanced settings`, or provided by the labelers/plugins, please check them out if
you need more customization.

## Updating the project structure

If you add sample folders after creating a project (e.g. a new pitch folder of an UTAU voicebank), use
`File` > `Reload Project Structure...` to let the labeler rebuild the subproject list from the current files. This is
available for labelers that construct subprojects, such as the UTAU singer labeler.

- New subprojects are added in the same way as when the project was created
- Existing subprojects keep their contents; only their sample directory and label file paths are updated if changed
- Subprojects that are no longer found are kept, unless you check them for removal in the confirmation dialog

While a project is open, vLabeler also watches the sample directories. When new sample files are added, it asks
whether to generate default entries for them. This works for labelers that are not continuous (e.g. UTAU), where each
subproject has its own sample directory. Files added while the project is closed are not detected; use
`Reload Project Structure...` or the sample list for them. You can turn this off in `Settings` > `Preferences...` >
`Auto reload` > `Detect new sample files`.
