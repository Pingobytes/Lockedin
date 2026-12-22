package com.google.android.datatransport.cct;

import com.google.android.datatransport.Encoding;
import com.google.android.datatransport.runtime.Destination;
import java.util.Collections;
import java.util.Set;

/** See TransportRuntime: this one goes nowhere. */
public final class CCTDestination implements Destination {
    public static final CCTDestination INSTANCE = new CCTDestination();
    public Set<Encoding> getSupportedEncodings() { return Collections.emptySet(); }
}
