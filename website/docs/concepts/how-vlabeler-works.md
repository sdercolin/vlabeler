---
sidebar_position: 1
title: How vLabeler works
---

# How vLabeler works

Most confusion in vLabeler comes from a few words that appear everywhere in the UI: *project*, *subproject*,
*sample*, *entry* and *labeler*. This page explains how they fit together.

## From files to entries

```
Project (my-voicebank.lbp)
├── Labeler: UTAU singer labeler
├── Subproject "C4"      ← sample directory C4/,  label file C4/oto.ini
│   ├── Sample _かかきかくけか.wav
│   │   ├── Entry "- かC4"
│   │   ├── Entry "a かC4"
│   │   └── ...
│   └── Sample _ささすぃさすせさ.wav
│       └── ...
└── Subproject "E4"      ← sample directory E4/,  label file E4/oto.ini
    └── ...
```

- **Project**: the `.lbp` file you open in vLabeler. It stores your edits, the labeler you chose and its settings.
  The project is *not* your label file: vLabeler writes the label file only when you export (see below).
- **Subproject**: a pair of one sample directory and one label file. For most labelers a project has exactly one
  subproject. Labelers for a whole voicebank, such as the **UTAU singer labeler**, create one subproject per folder
  (e.g. one per pitch), so you can edit everything in one project. Use **Navigate** > **Go to Subproject...** to
  switch between them.
- **Sample**: an audio file in the sample directory.
- **Entry**: one label, i.e. one line in your label file. An entry has a name, a start and an end in its sample, and
  the parameter lines defined by the labeler (for UTAU: offset, overlap, preutterance, fixed and cutoff). One sample
  can contain many entries, like the different aliases recorded in one VCV sample.

## The labeler decides everything format-specific

vLabeler itself knows nothing about UTAU or NNSVS. A [labeler](../customization/labelers) tells it:

- how to read your label file into entries, and how to write them back;
- which parameter lines an entry has, with their colors and rules;
- how to find the samples and build subprojects from your folders.

This is why [choosing the right labeler](../getting-started/choosing-a-labeler) is the most important step when
creating a project.

## Independent entries vs. connected entries

Labelers work in one of two styles:

- **Independent entries** (UTAU oto): each entry is edited on its own. Entries in the same sample may overlap or
  leave gaps. You edit one entry at a time.
- **Connected entries** (NNSVS/ENUNU, Sinsy, Audacity, DiffSinger labels): the entries of a sample form a continuous
  sequence, and each entry ends exactly where the next one starts. Moving a border changes both neighbors. You
  usually edit all entries of a sample at once in the [multi-entry editing mode](../editor/multi-entry-editing),
  and split entries with the [Scissors tool](../editor/tools#scissors).

## Save vs. export

| Action | Writes | Menu |
| --- | --- | --- |
| Save | the project file (`.lbp`) | **File** > **Save** |
| Export | the label file your target software reads (e.g. `oto.ini`) | **File** > **Export Label File...** |

Your target software never sees your edits until you export. You can:

- use **File** > **Export Label File Overwriting** (or **Export All Label Files Overwriting** for multiple
  subprojects) to write back to the original label files directly;
- turn on **Auto-export** when creating a project, so that every save also overwrites the label file.

Projects created by [Quick edit](../getting-started/quick-edit) have auto-export enabled by default.

## What else is in the project folder

Besides the `.lbp` file, vLabeler creates a `<project name>.lbp.caches` folder next to it. It holds rendered
waveforms and spectrograms, so that reopening the project is fast. It is safe to delete; use
**File** > **Invalidate Caches** if the charts look outdated.
