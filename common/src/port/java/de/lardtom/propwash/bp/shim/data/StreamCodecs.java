package de.lardtom.propwash.bp.shim.data;

import com.mojang.datafixers.util.Function10;
import com.mojang.datafixers.util.Function11;
import com.mojang.datafixers.util.Function12;
import com.mojang.datafixers.util.Function13;
import com.mojang.datafixers.util.Function14;
import com.mojang.datafixers.util.Function15;
import com.mojang.datafixers.util.Function16;
import com.mojang.datafixers.util.Function7;
import com.mojang.datafixers.util.Function8;
import com.mojang.datafixers.util.Function9;
import net.minecraft.network.codec.StreamCodec;

import java.util.function.Function;

public final class StreamCodecs {
    private StreamCodecs() {
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            Function7<TA, TB, TC, TD, TE, TF, TG, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            Function8<TA, TB, TC, TD, TE, TF, TG, TH, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            Function9<TA, TB, TC, TD, TE, TF, TG, TH, TI, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            StreamCodec<? super B, TJ> codecJ, Function<C, TJ> getterJ,
            Function10<TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                TJ vJ = codecJ.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI, vJ);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
                codecJ.encode(buffer, getterJ.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            StreamCodec<? super B, TJ> codecJ, Function<C, TJ> getterJ,
            StreamCodec<? super B, TK> codecK, Function<C, TK> getterK,
            Function11<TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                TJ vJ = codecJ.decode(buffer);
                TK vK = codecK.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI, vJ, vK);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
                codecJ.encode(buffer, getterJ.apply(value));
                codecK.encode(buffer, getterK.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            StreamCodec<? super B, TJ> codecJ, Function<C, TJ> getterJ,
            StreamCodec<? super B, TK> codecK, Function<C, TK> getterK,
            StreamCodec<? super B, TL> codecL, Function<C, TL> getterL,
            Function12<TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                TJ vJ = codecJ.decode(buffer);
                TK vK = codecK.decode(buffer);
                TL vL = codecL.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI, vJ, vK, vL);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
                codecJ.encode(buffer, getterJ.apply(value));
                codecK.encode(buffer, getterK.apply(value));
                codecL.encode(buffer, getterL.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            StreamCodec<? super B, TJ> codecJ, Function<C, TJ> getterJ,
            StreamCodec<? super B, TK> codecK, Function<C, TK> getterK,
            StreamCodec<? super B, TL> codecL, Function<C, TL> getterL,
            StreamCodec<? super B, TM> codecM, Function<C, TM> getterM,
            Function13<TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                TJ vJ = codecJ.decode(buffer);
                TK vK = codecK.decode(buffer);
                TL vL = codecL.decode(buffer);
                TM vM = codecM.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI, vJ, vK, vL, vM);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
                codecJ.encode(buffer, getterJ.apply(value));
                codecK.encode(buffer, getterK.apply(value));
                codecL.encode(buffer, getterL.apply(value));
                codecM.encode(buffer, getterM.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM, TN> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            StreamCodec<? super B, TJ> codecJ, Function<C, TJ> getterJ,
            StreamCodec<? super B, TK> codecK, Function<C, TK> getterK,
            StreamCodec<? super B, TL> codecL, Function<C, TL> getterL,
            StreamCodec<? super B, TM> codecM, Function<C, TM> getterM,
            StreamCodec<? super B, TN> codecN, Function<C, TN> getterN,
            Function14<TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM, TN, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                TJ vJ = codecJ.decode(buffer);
                TK vK = codecK.decode(buffer);
                TL vL = codecL.decode(buffer);
                TM vM = codecM.decode(buffer);
                TN vN = codecN.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI, vJ, vK, vL, vM, vN);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
                codecJ.encode(buffer, getterJ.apply(value));
                codecK.encode(buffer, getterK.apply(value));
                codecL.encode(buffer, getterL.apply(value));
                codecM.encode(buffer, getterM.apply(value));
                codecN.encode(buffer, getterN.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM, TN, TO> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            StreamCodec<? super B, TJ> codecJ, Function<C, TJ> getterJ,
            StreamCodec<? super B, TK> codecK, Function<C, TK> getterK,
            StreamCodec<? super B, TL> codecL, Function<C, TL> getterL,
            StreamCodec<? super B, TM> codecM, Function<C, TM> getterM,
            StreamCodec<? super B, TN> codecN, Function<C, TN> getterN,
            StreamCodec<? super B, TO> codecO, Function<C, TO> getterO,
            Function15<TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM, TN, TO, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                TJ vJ = codecJ.decode(buffer);
                TK vK = codecK.decode(buffer);
                TL vL = codecL.decode(buffer);
                TM vM = codecM.decode(buffer);
                TN vN = codecN.decode(buffer);
                TO vO = codecO.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI, vJ, vK, vL, vM, vN, vO);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
                codecJ.encode(buffer, getterJ.apply(value));
                codecK.encode(buffer, getterK.apply(value));
                codecL.encode(buffer, getterL.apply(value));
                codecM.encode(buffer, getterM.apply(value));
                codecN.encode(buffer, getterN.apply(value));
                codecO.encode(buffer, getterO.apply(value));
            }
        };
    }

    public static <B, C, TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM, TN, TO, TP> StreamCodec<B, C> composite(
            StreamCodec<? super B, TA> codecA, Function<C, TA> getterA,
            StreamCodec<? super B, TB> codecB, Function<C, TB> getterB,
            StreamCodec<? super B, TC> codecC, Function<C, TC> getterC,
            StreamCodec<? super B, TD> codecD, Function<C, TD> getterD,
            StreamCodec<? super B, TE> codecE, Function<C, TE> getterE,
            StreamCodec<? super B, TF> codecF, Function<C, TF> getterF,
            StreamCodec<? super B, TG> codecG, Function<C, TG> getterG,
            StreamCodec<? super B, TH> codecH, Function<C, TH> getterH,
            StreamCodec<? super B, TI> codecI, Function<C, TI> getterI,
            StreamCodec<? super B, TJ> codecJ, Function<C, TJ> getterJ,
            StreamCodec<? super B, TK> codecK, Function<C, TK> getterK,
            StreamCodec<? super B, TL> codecL, Function<C, TL> getterL,
            StreamCodec<? super B, TM> codecM, Function<C, TM> getterM,
            StreamCodec<? super B, TN> codecN, Function<C, TN> getterN,
            StreamCodec<? super B, TO> codecO, Function<C, TO> getterO,
            StreamCodec<? super B, TP> codecP, Function<C, TP> getterP,
            Function16<TA, TB, TC, TD, TE, TF, TG, TH, TI, TJ, TK, TL, TM, TN, TO, TP, C> factory) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                TA vA = codecA.decode(buffer);
                TB vB = codecB.decode(buffer);
                TC vC = codecC.decode(buffer);
                TD vD = codecD.decode(buffer);
                TE vE = codecE.decode(buffer);
                TF vF = codecF.decode(buffer);
                TG vG = codecG.decode(buffer);
                TH vH = codecH.decode(buffer);
                TI vI = codecI.decode(buffer);
                TJ vJ = codecJ.decode(buffer);
                TK vK = codecK.decode(buffer);
                TL vL = codecL.decode(buffer);
                TM vM = codecM.decode(buffer);
                TN vN = codecN.decode(buffer);
                TO vO = codecO.decode(buffer);
                TP vP = codecP.decode(buffer);
                return factory.apply(vA, vB, vC, vD, vE, vF, vG, vH, vI, vJ, vK, vL, vM, vN, vO, vP);
            }

            @Override
            public void encode(B buffer, C value) {
                codecA.encode(buffer, getterA.apply(value));
                codecB.encode(buffer, getterB.apply(value));
                codecC.encode(buffer, getterC.apply(value));
                codecD.encode(buffer, getterD.apply(value));
                codecE.encode(buffer, getterE.apply(value));
                codecF.encode(buffer, getterF.apply(value));
                codecG.encode(buffer, getterG.apply(value));
                codecH.encode(buffer, getterH.apply(value));
                codecI.encode(buffer, getterI.apply(value));
                codecJ.encode(buffer, getterJ.apply(value));
                codecK.encode(buffer, getterK.apply(value));
                codecL.encode(buffer, getterL.apply(value));
                codecM.encode(buffer, getterM.apply(value));
                codecN.encode(buffer, getterN.apply(value));
                codecO.encode(buffer, getterO.apply(value));
                codecP.encode(buffer, getterP.apply(value));
            }
        };
    }
}
