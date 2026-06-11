package com.macronis.zen.service;

import com.macronis.zen.bale.BaleApiResponse;
import com.macronis.zen.bale.BaleClient;
import com.macronis.zen.config.ConfigManager;
import com.macronis.zen.ZenBaleBridge;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class MessageQueue {

    private final ZenBaleBridge plugin;
    private final BaleClient client;
    private final ConfigManager configManager;
    private final RateLimiter rateLimiter;
    private final BlockingQueue<QueuedMessage> queue = new LinkedBlockingQueue<>(5000);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread worker;

    public MessageQueue(ZenBaleBridge plugin, BaleClient client, ConfigManager configManager, RateLimiter rateLimiter) {
        this.plugin = plugin;
        this.client = client;
        this.configManager = configManager;
        this.rateLimiter = rateLimiter;
    }

    public void start() {
        if (!running.compareAndSet(false, true)) return;
        worker = new Thread(this::process, "Zen-Bale-Worker");
        worker.setDaemon(true);
        worker.start();
    }

    public void stop() {
        if (!running.compareAndSet(true, false)) return;
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
        queue.clear();
    }

    public boolean enqueue(String sender, String message) {
        if (!running.get()) return false;
        if (!rateLimiter.tryAcquire(sender)) {
            plugin.getLogger().warning("Rate limit exceeded for sender: " + sender);
            return false;
        }
        QueuedMessage msg = new QueuedMessage(sender, message);
        return queue.offer(msg);
    }

    public int getQueueSize() {
        return queue.size();
    }

    private void process() {
        while (running.get() && !Thread.currentThread().isInterrupted()) {
            try {
                QueuedMessage msg = queue.poll(1, TimeUnit.SECONDS);
                if (msg == null) continue;

                BaleApiResponse response = client.sendMessage(configManager.getGroupId(), msg.message);
                if (!response.isOk()) {
                    plugin.getLogger().severe("Failed to send Bale message [" + msg.sender + "]: " + response.getError());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                plugin.getLogger().severe("Unexpected error in Bale worker: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    private static class QueuedMessage {
        final String sender;
        final String message;

        QueuedMessage(String sender, String message) {
            this.sender = sender;
            this.message = message;
        }
    }
}