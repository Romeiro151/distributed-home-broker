package iscot;

import java.util.ArrayDeque;

public class BlockingQueue<T> {
    private final ArrayDeque<T> elementos = new ArrayDeque<>();
    private final int capacidade;

    public BlockingQueue(int capacidade){
        if(capacidade <= 0){
            throw new IllegalArgumentException("A capacidade tem de ser positiva");
        }
        this.capacidade = capacidade;
    }

    public synchronized void put(T evento) throws InterruptedException {
        while(elementos.size() >= capacidade){
            wait();
        }

        elementos.addLast(evento);
        notifyAll();
    }

    public synchronized T take() throws InterruptedException {
        while(elementos.isEmpty()){
            wait();
        }

        T elemento = elementos.removeFirst();
        notifyAll();
        return elemento;
    }

    public synchronized T peek() throws InterruptedException {
        while(elementos.isEmpty()){
            wait();
        }
        
        return elementos.peekFirst();
    }

    public boolean isEmpty(){
        return elementos.isEmpty();
    }
}