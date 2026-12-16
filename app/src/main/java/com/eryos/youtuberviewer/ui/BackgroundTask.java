package com.eryos.youtuberviewer.ui;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tarea que se ejecuta en un hilo de fondo y entrega el resultado en el hilo principal.
 * Se implementa con una subclase (anónima o con nombre) que define qué cargar y qué hacer con el resultado.
 * Si se llama a {@link #cancel()} antes de terminar, no se entrega nada.
 *
 * @param <T> Tipo del resultado
 */
public abstract class BackgroundTask<T> {

    private static final ExecutorService SHARED_EXECUTOR = Executors.newFixedThreadPool(4);
    private static final Handler MAIN_THREAD_HANDLER = new Handler(Looper.getMainLooper());

    private volatile boolean cancelled;

    /**
     * Trabajo bloqueante (red, disco). Se ejecuta en segundo plano.
     * @return Resultado
     * @throws Exception Cualquier error, que se entrega a {@link #onFailed(Exception)}
     */
    protected abstract T runInBackground() throws Exception;

    /**
     * Se ejecuta en el hilo principal con el resultado.
     */
    protected abstract void onSucceeded(T result);

    /**
     * Se ejecuta en el hilo principal si {@link #runInBackground()} lanzó una excepción.
     */
    protected abstract void onFailed(Exception error);

    /**
     * Lanza la tarea en el ejecutor compartido.
     * @return La propia tarea, para poder cancelarla
     */
    public BackgroundTask<T> start() {
        return startOn(SHARED_EXECUTOR);
    }

    /**
     * Lanza la tarea en un ejecutor concreto (por ejemplo, uno de un solo hilo para serializar trabajos pesados).
     * @param executor Ejecutor a usar
     * @return La propia tarea, para poder cancelarla
     */
    public BackgroundTask<T> startOn(Executor executor) {
        executor.execute(new BackgroundRunnable());
        return this;
    }

    /**
     * Evita que se entregue el resultado (por ejemplo al destruir la pantalla).
     */
    public void cancel() {
        cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    private class BackgroundRunnable implements Runnable {
        @Override
        public void run() {
            try {
                T result = runInBackground();
                MAIN_THREAD_HANDLER.post(new DeliverSuccess(result));
            } catch (Exception error) {
                MAIN_THREAD_HANDLER.post(new DeliverFailure(error));
            }
        }
    }

    private class DeliverSuccess implements Runnable {
        private final T result;

        DeliverSuccess(T result) {
            this.result = result;
        }

        @Override
        public void run() {
            if (!cancelled) onSucceeded(result);
        }
    }

    private class DeliverFailure implements Runnable {
        private final Exception error;

        DeliverFailure(Exception error) {
            this.error = error;
        }

        @Override
        public void run() {
            if (!cancelled) onFailed(error);
        }
    }
}
