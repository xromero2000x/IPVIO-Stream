# T-708 Sharp picture from the app decoder on older GPUs

Ordered by the repository owner on 30 Dec 2026, after the question whether the app works on a Xiaomi Mi Box S, first generation (Amlogic S905X, Mali-450, 2 GB, 8 GB).

## What was wrong

`decoder.c` worked out the place of every pixel in the fragment shader (`t - n`, `t + n`: two lines of an interlaced picture are mixed; `n` is 0 for other pictures). Mali-400 and Mali-450 calculate there with 16 bit only. From the middle of the picture on, such a number has 1024 steps per half, a Full HD picture has 960 columns there: places are off by up to half a column, so fine detail gets softer. Only pictures decoded by the app are concerned, not those of the decoder of the device.

## Change

The three places (`t`, `above`, `below`) are worked out in the vertex shader, which has 32 bit, and go to the texture unchanged. On these GPUs a varying used directly as a place keeps more than 16 bit (known from the documentation of the GPU family, **not checked on a device**). No other line changed; both libraries were built again, FFmpeg is the same. No extra work per pixel.

Other ways: a second program for pictures that are not interlaced (more code for the same result), 16 bit places split into two numbers (slower). Neither is needed.

## Limits

- HDR shown with normal colors by the app: the curves are calculated per pixel. With 16 bit, dark areas may show steps on these GPUs. The Mi Box S decodes HEVC with 10 bit itself, so this path is rare there. Not changed.
- Where the picture is scaled to the screen by the GPU, the softness had less effect than in the test picture.

## Checks

- With the OpenGL of the computer (32 bit), before and after: Full HD test pictures with single pixel detail, progressive, interlaced and HDR are the same, 0 pixels differ.
- The old shader with places rounded to 16 bit: in the picture with single pixel detail 95 % of the pixels are off by more than 8 steps of 255, in a normal test picture about 1 %. This is a simulation, not a measurement on a Mali-450.
- The unchanged source gave byte for byte the libraries of the repository, so the new ones differ only through this change.
- Unit tests: see `docs/tasks/WORK_STATE.md`.

Not device tested. Device steps: B-1013.
