package com.google.android.datatransport.runtime;

import android.content.Context;
import com.google.android.datatransport.Encoding;
import com.google.android.datatransport.Event;
import com.google.android.datatransport.Transformer;
import com.google.android.datatransport.Transport;
import com.google.android.datatransport.TransportFactory;
import com.google.android.datatransport.TransportScheduleCallback;

/**
 * ML Kit's phone AI (genai-prompt) wants to send usage logs to Google and does not start without the classes for that.
 * This app leaves the real ones out (see build.gradle.kts). These have the same names and drop each log.
 */
public final class TransportRuntime {
    private static final TransportRuntime IT = new TransportRuntime();
    public static void initialize(Context ctx) {}
    public static TransportRuntime getInstance() { return IT; }
    public TransportFactory newFactory(Destination d) { return new Nowhere(); }

    private static final class Nowhere implements TransportFactory {
        @Override @Deprecated public <T> Transport<T> getTransport(String name, Class<T> type, Transformer<T, byte[]> t) { return new Drop<>(); }
        @Override public <T> Transport<T> getTransport(String name, Class<T> type, Encoding e, Transformer<T, byte[]> t) { return new Drop<>(); }
    }
    private static final class Drop<T> implements Transport<T> {
        @Override public void send(Event<T> e) {}
        @Override public void schedule(Event<T> e, TransportScheduleCallback c) { c.onSchedule(null); }
    }
}
