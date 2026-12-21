package com.lockedin.morning.ui.theme;

import androidx.compose.foundation.layout.Arrangement;
import androidx.compose.foundation.layout.BoxKt;
import androidx.compose.foundation.layout.BoxScope;
import androidx.compose.foundation.layout.BoxScopeInstance;
import androidx.compose.foundation.layout.ColumnKt;
import androidx.compose.foundation.layout.ColumnScope;
import androidx.compose.foundation.layout.ColumnScopeInstance;
import androidx.compose.foundation.layout.RowKt;
import androidx.compose.foundation.layout.RowScope;
import androidx.compose.foundation.layout.RowScopeInstance;
import androidx.compose.runtime.ComposablesKt;
import androidx.compose.runtime.Composer;
import androidx.compose.ui.Alignment;
import androidx.compose.ui.ComposedModifierKt;
import androidx.compose.ui.Modifier;
import androidx.compose.ui.layout.MeasurePolicy;
import androidx.compose.ui.node.ComposeUiNode;
import kotlin.Unit;
import kotlin.jvm.functions.Function2;

/**
 * The start of a Row, a Column and a Box, one time for the whole app. Compose copies this code to each place that uses
 * a layout, and this app has more than 1,000 of them. See Layouts.kt. Java, because Kotlin hides these parts of Compose.
 */
public final class Nodes {
    private Nodes() {}

    public static final RowScope ROW = RowScopeInstance.INSTANCE;
    public static final ColumnScope COLUMN = ColumnScopeInstance.INSTANCE;
    public static final BoxScope BOX = BoxScopeInstance.INSTANCE;

    public static void row(Composer c, Modifier m, Arrangement.Horizontal a, Alignment.Vertical v) {
        start(c, m, RowKt.rowMeasurePolicy(a, v, c, 0));
    }

    public static void column(Composer c, Modifier m, Arrangement.Vertical a, Alignment.Horizontal h) {
        start(c, m, ColumnKt.columnMeasurePolicy(a, h, c, 0));
    }

    public static void box(Composer c, Modifier m, Alignment a, boolean min) {
        start(c, m, BoxKt.maybeCachedBoxMeasurePolicy(a, min));
    }

    /** The same steps as Layout() in Compose 1.8. */
    private static void start(Composer c, Modifier modifier, MeasurePolicy policy) {
        int hash = ComposablesKt.getCurrentCompositeKeyHash(c, 0);
        Object locals = c.getCurrentCompositionLocalMap();
        Modifier m = ComposedModifierKt.materializeModifier(c, modifier);
        c.startReusableNode();
        if (c.getInserting()) c.createNode(ComposeUiNode.Companion.getConstructor()); else c.useNode();
        set(c, policy, ComposeUiNode.Companion.getSetMeasurePolicy());
        set(c, locals, ComposeUiNode.Companion.getSetResolvedCompositionLocals());
        set(c, hash, ComposeUiNode.Companion.getSetCompositeKeyHash());
        set(c, m, ComposeUiNode.Companion.getSetModifier());
    }

    @SuppressWarnings("unchecked")
    private static void set(Composer c, Object value, Function2<ComposeUiNode, ?, Unit> to) {
        if (c.getInserting() || !value.equals(c.rememberedValue())) {
            c.updateRememberedValue(value);
            c.apply(value, (Function2<ComposeUiNode, Object, Unit>) to);
        }
    }
}
