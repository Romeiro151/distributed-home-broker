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
            wait(); // espera até haver espaço
        }

        elementos.addLast(evento);
        notifyAll(); // avisa quem espera por um evento
    }

    public synchronized T take() throws InterruptedException {
        while(elementos.isEmpty()){
            wait(); // espera até haver um evento
        }

        T elemento = elementos.removeFirst();
        notifyAll(); // avisa quem espera por espaço
        return elemento;
    }

    public synchronized T peek() throws InterruptedException {
        while(elementos.isEmpty()){
            wait(); // espera até haver um evento
        }

        return elementos.peekFirst(); // devolve null se estiver vazia
    }

    public synchronized boolean isEmpty(){
        return elementos.isEmpty();
    }
}