#!/usr/bin/env python3
"""Source-level regression checks for Fabric Living Wind renderer compatibility."""
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parent.parent
paths = {
    '1.20.1': root / 'shared/java/mc1201/xyz/bonfiremc/windy/particle/WindParticle.java',
    '1.21.1': root / 'shared/java/mc1211-fabric/xyz/bonfiremc/windy/particle/WindParticle.java',
}
checks = 0


def check(condition, message):
    global checks
    checks += 1
    if not condition:
        raise AssertionError(message)


for version, path in paths.items():
    text = path.read_text(encoding='utf-8')
    check('if (!LivingWindCompat.isActive())' in text, f'{version}: inactive fallback missing')
    check('super.render(buffer, camera, partialTick)' in text, f'{version}: vanilla standalone renderer missing')
    check('renderLivingWindQuad(buffer, camera, livingWindRotation(), partialTick)' in text, f'{version}: custom wind renderer missing')
    check('private void renderLivingWindQuad(' in text, f'{version}: custom renderer missing')
    check('new Quaternionf().rotateY(yaw)' in text, f'{version}: world wind orientation missing')
    check('(Math.atan2(-windZ, windX) + Math.PI)' in text, f'{version}: visible texture motion reversed')
    quad = text.split('private void renderLivingWindQuad(', 1)[1].split('private void renderVertex(', 1)[0]
    check(len(re.findall(r'\brenderVertex\(buffer, corners\[', quad)) == 8, f'{version}: quad must draw both faces')
    check('LivingWindCompat.velocityX(strong)' in text and 'LivingWindCompat.velocityZ(strong)' in text,
          f'{version}: particle travel velocity not wind aligned')
    check('import com.macatmovie.' not in text, f'{version}: hard dependency on Living Wind')

check('buffer.addVertex(' in paths['1.21.1'].read_text(), '1.21.1: vertex API mismatch')
check('buffer.vertex(' in paths['1.20.1'].read_text(), '1.20.1: vertex API mismatch')
for version, sources in [('1.20.1', 'mc1201'), ('1.21.1', 'mc1211-fabric')]:
    gradle = (root / f'targets/fabric-{version}/build.gradle').read_text()
    check(f"'../../shared/java/{sources}'" in gradle, f'{version}: particle renderer source directory not compiled')

compat = (root / 'shared/java/mc1x-common/xyz/bonfiremc/windy/LivingWindCompat.java').read_text()
check('Class.forName("com.macatmovie.livingwind.api.ClientWindApi")' in compat, 'optional API bridge missing')
check('getMethod("hasWindState")' in compat, 'wind state binding missing')
check('getMethod("directionDegrees")' in compat, 'wind direction binding missing')
check('getMethod("localStrength")' in compat, 'wind strength binding missing')
check('mod_version=1.2.1.1' in (root / 'gradle.properties').read_text(), 'unexpected version change')
print(f'PASS: {checks} Fabric Windy/Living Wind source checks')
