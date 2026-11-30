SIZE = 108
OFFSET = 34
R1 = 4
R2 = 6

def arc(x, y, r=R1, flip=0):
    return f'A {r} {r} 0 0 {flip} {x} {y}'

path = ' '.join([
    f'M {SIZE - OFFSET - R1},{OFFSET}',
    f'H {OFFSET + R2}',
    arc(OFFSET + R2, OFFSET + 2 * R2, r=R2),
    f'H {SIZE - OFFSET - R1}',
    arc(SIZE - OFFSET, OFFSET + 2 * R2 + R1, flip=1),
    f'V {SIZE - OFFSET - R1}',
    arc(SIZE - OFFSET - R1, SIZE - OFFSET, flip=1),
    f'H {OFFSET + R2}',
    arc(OFFSET, SIZE - OFFSET - R2, r=R2, flip=1),
    f'V {OFFSET + R2}',
])

svg = f"""<vector
  xmlns:android="http://schemas.android.com/apk/res/android"
  android:width="108dp"
  android:height="108dp"
  android:viewportWidth="108"
  android:viewportHeight="108">
  <path
    android:pathData="{path}"
    android:strokeColor="#FFFFFFFF"
    android:strokeWidth="5"
    android:strokeLineCap="round" />
</vector>"""

print(svg)
