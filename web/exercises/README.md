# Exercise visuals

The "How to" sheet plays the animation for an exercise from this folder. If an
exercise has no file here, it shows "No animation yet". The form tips are
always shown either way.

Name the file after the exercise in lowercase with dashes:

| Exercise               | File name                  | Status                                   |
| ---------------------- | -------------------------- | ---------------------------------------- |
| Incline dumbbell press | incline-dumbbell-press.mp4 | missing                                  |
| Bench press            | bench-press.mp4            | missing                                  |
| Overhead press         | overhead-press.mp4         | ✓ (VitalAnimations barbell-overhead-press) |
| Lateral raise          | lateral-raise.mp4          | ✓ (VitalAnimations dumbbell-lateral-raise) |
| Triceps pushdown       | triceps-pushdown.mp4       | ✓ (VitalAnimations cable-tricep-pushdown)  |
| Goblet squat           | goblet-squat.mp4           | ✓ (VitalAnimations dumbbell-goblet-squat)  |
| Romanian deadlift      | romanian-deadlift.mp4      | ✓ (VitalAnimations romanian-deadlift)      |
| Lunge                  | lunge.mp4                  | ✓ (VitalAnimations barbell-lunge)          |
| Leg press              | leg-press.mp4              | ✓ (VitalAnimations leg-press)              |
| Calf raise             | calf-raise.mp4             | missing                                  |
| Pull-up                | pull-up.mp4                | missing                                  |
| Seated cable row       | seated-cable-row.mp4       | missing                                  |
| Face pull              | face-pull.mp4              | missing                                  |
| Dead bug               | dead-bug.mp4               | missing                                  |
| Plank                  | plank.mp4                  | missing                                  |

Allowed types: .mp4 .webm .gif .png .jpg .webp .svg (an .mp4 wins over a .gif
with the same name). Exercises from posts that aren't in this list work too, for
example "Barbell row 3x10" uses barbell-row.mp4.

Only add files you have the right to use. Publish after adding files (the list of animations is updated automatically):
`firebase deploy --only hosting`

## Licence

The animations marked ✓ above are by VitalAnimations and are used under
licence. They are **not** covered by the MIT License in the repository's
[`LICENSE`](../../LICENSE) file, and they may not be reused outside Setmate
without VitalAnimations' permission.
