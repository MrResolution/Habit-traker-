# Avatar part sheets

`source/sheet1-5.webp` are the generated part sheets (3x3 parts each, on green). The
prompts that made them are in `docs/avatar-sheet-prompts/`.

Sheet 5 was drawn on top of a template of the app's real head, so its parts fit without any
positioning. Use the same method for new hair, beards or hats: make the template with
`make_fit_template.py`, have the parts drawn onto it, and add them to `FITTED` or `UNDER_HAT`.

Rebuild the app's layers (needs numpy, scipy and Pillow):

```bash
python3 tools/avatar-sheets/build_layers.py app/src/main/res/drawable-nodpi
```

Each entry in `PARTS` says which sheet cell a part comes from, its colours, and where and
how large it sits on the head. Earrings and the filled sunglasses are drawn in code.

Check the result by stacking the layers the way the app does (`hair`, `big`, `fit` or `rest`):

```bash
python3 tools/avatar-sheets/preview.py app/src/main/res/drawable-nodpi /tmp/preview.png fit
```
