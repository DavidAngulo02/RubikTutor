// Verification script for RubikTutor Web solvers
import { CubeState, parseMoveSequence, FACE_MOVES } from '../src/core/cubeModels';
import { validateCube } from '../src/core/cubeValidator';
import { solveBeginner } from '../src/core/solvers/beginnerSolver';
import { solvePro, OCLL_DEFS, PLL_DEFS } from '../src/core/solvers/proSolver';
import { solveOptimal } from '../src/core/solvers/optimalSolver';

function assert(cond: boolean, msg: string) {
  if (!cond) {
    console.error('❌ FAIL:', msg);
    process.exit(1);
  }
}

async function main() {
  // 1. Group identity tests
  const s = CubeState.solved();
  assert(s.applyAll(parseMoveSequence("R U R' U'").flatMap((x) => [x])).key !== s.key, 'Sexy move changes solved');
  let tmp = s;
  for (let i = 0; i < 6; i++) tmp = tmp.applyAll(parseMoveSequence("R U R' U'"));
  assert(tmp.isSolved(), "(R U R' U')^6 must equal identity");

  // 2. Verify all 7 OCLLs preserve F2L + cross and orient U to all yellow!
  const yt = s.applyZ2();
  for (const def of OCLL_DEFS) {
    const moves = parseMoveSequence(def.seq);
    const inv = moves.slice().reverse().map((m) => {
      if (m.isFlipZ2) return m;
      const t = (4 - m.turns) % 4;
      const suf = t === 1 ? '' : t === 2 ? '2' : "'";
      return parseMoveSequence(`${m.face}${suf}`)[0];
    });
    const scrambled = yt.applyAll(inv);
    // Check cross still yellow
    const crossOk = [1, 3, 5, 7].every((i) => scrambled.get('U', i) === 'Y');
    const solvedAfter = scrambled.applyAll(moves);
    const uAllY = [0, 1, 2, 3, 4, 5, 6, 7, 8].every((i) => solvedAfter.get('U', i) === 'Y');
    assert(crossOk, `OCLL ${def.name} breaks yellow cross!`);
    assert(uAllY, `OCLL ${def.name} fails to orient U!`);
    const proSteps = solvePro(scrambled);
    const norm = validateCube(scrambled).reorientedCube ?? scrambled;
    const afterPro = norm.applyAll(proSteps.map((st) => st.op));
    assert(afterPro.isSolved() && proSteps[proSteps.length - 1].cubeAfter.isSolved(), `solvePro failed on ${def.name}`);
  }
  console.log(`✅ All ${OCLL_DEFS.length} OCLL definitions verified!`);

  // 3. Verify all 21 PLLs preserve all yellow U and solve cleanly!
  for (const def of PLL_DEFS) {
    const moves = parseMoveSequence(def.seq);
    const inv = moves.slice().reverse().map((m) => {
      const t = (4 - m.turns) % 4;
      const suf = t === 1 ? '' : t === 2 ? '2' : "'";
      return parseMoveSequence(`${m.face}${suf}`)[0];
    });
    const scrambled = yt.applyAll(inv);
    const uAllY = [0, 1, 2, 3, 4, 5, 6, 7, 8].every((i) => scrambled.get('U', i) === 'Y');
    assert(uAllY, `PLL ${def.name} breaks yellow U face!`);
    const proSteps = solvePro(scrambled);
    const norm = validateCube(scrambled).reorientedCube ?? scrambled;
    const afterPro = norm.applyAll(proSteps.map((st) => st.op));
    assert(afterPro.isSolved() && proSteps[proSteps.length - 1].cubeAfter.isSolved(), `solvePro failed on ${def.name}`);
  }
  console.log(`✅ All ${PLL_DEFS.length} PLL definitions verified!`);

  // 4. Verify short finishes (1..5 moves away)
  for (let d = 1; d <= 5; d++) {
    const { cube } = CubeState.scramble(d, 100 + d);
    const pro = solvePro(cube);
    const beg = solveBeginner(cube);
    assert(cube.applyAll(pro.map((x) => x.op)).isSolved(), `Pro failed on ${d}-move scramble`);
    assert(pro.length <= d, `Pro took ${pro.length} moves on ${d}-move scramble (expected <= ${d})!`);
    console.log(`   Distance ${d}: Pro=${pro.length} moves vs Beginner=${beg.length} moves`);
  }

  // 5. Verify 100 full 20-move random scrambles!
  let begTotal = 0;
  let proTotal = 0;
  let proMax = 0;
  let begMax = 0;
  for (let i = 0; i < 100; i++) {
    const { cube } = CubeState.scramble(20, 1000 + i * 17);
    const v = validateCube(cube);
    assert(v.isValid, `Scramble ${i} failed validation: ${v.errors.join(', ')}`);

    const begSteps = solveBeginner(cube);
    assert(cube.applyAll(begSteps.map((x) => x.op)).isSolved(), `Beginner failed on scramble ${i}`);

    const proSteps = solvePro(cube);
    const finalPro = cube.applyAll(proSteps.map((x) => x.op));
    assert(finalPro.isSolved(), `Pro failed on scramble ${i}! Final: ${finalPro.serialize()}`);

    begTotal += begSteps.length;
    proTotal += proSteps.length;
    begMax = Math.max(begMax, begSteps.length);
    proMax = Math.max(proMax, proSteps.length);
  }
  console.log(
    `✅ 100/100 random scrambles solved! Beginner avg=${(begTotal / 100).toFixed(1)} (max ${begMax}) | Pro avg=${(proTotal / 100).toFixed(1)} (max ${proMax})`
  );

  // 6. Verify Kociemba optimal solver on 5 scrambles
  let optTotal = 0;
  for (let i = 0; i < 5; i++) {
    const { cube } = CubeState.scramble(20, 5000 + i);
    const optSteps = await solveOptimal(cube);
    assert(cube.applyAll(optSteps.map((x) => x.op)).isSolved(), `Optimal failed on scramble ${i}`);
    optTotal += optSteps.length;
  }
  console.log(`✅ Kociemba Optimal verified! 5/5 avg=${(optTotal / 5).toFixed(1)} moves`);
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
