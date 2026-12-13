package iscot.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import iscot.ModifiedCountDownLatch;
import iscot.enums.Type;
import iscot.event.Event;
import iscot.event.SensorEvent;
import iscot.event.HighOrderLevelEvent;
import iscot.event.ReceptionConfirmationEvent;

public class IscoTServer {
    public static final int PORTO = 8080;
    public static final int TEMPO_ESPERA_COUNTDOWN = 3000;

    private final int porto;
    private int numeroProxID = 1;
    private List<ClientHandler> clientesConectados = new ArrayList<>();
    private final Topic topicoSensor = new Topic("SENSOR", Type.DECIDER, CAPACIDADE);
    private final Topic topicoOrdens = new Topic("HIGHLEVELORDER", Type.ACTUATOR, CAPACIDADE);

    public IscoTServer(int porto){
        this.porto = porto;
    }

    public void startServing() throws IOException {

        // Cria-se uma Thread dedicada a tratamento dos eventos de cada tópico.
        for(Topic topico : new Topic[]{topicoSensor, topicoOrdens}){
            Thread eventProcesser = new Thread (() ->{
                try{
                    processEvents(topico);
                }catch (InterruptedException e){
                    Thread.currentThread().interrupt();
                }
            }, "Tópico - " + topico.getNome());
            eventProcesser.start();
        }

        // Inicialização do Server.
        ServerSocket socket = new ServerSocket(porto);
        System.out.println("[IscoT Server] - A iniciar no porto " + porto);
        try{
            while(true){
                Socket socketParaCliente = socket.accept();
                System.out.println("[IscoT Server] - Nova ligação recebida e aceite em " + socketParaCliente.getInetAddress());

                //Start do servidor dedicado para o cliente
                ClientHandler client = new ClientHandler(socketParaCliente, this);
                client.start();
            }
        } finally {
            socket.close();
        }
    }

    // Função usada pela Thread.
    public void processEvents(Topic topico) throws InterruptedException{

        // Tenta retirar o primeiro evento da BlockedQueue
        while(!Thread.currentThread().isInterrupted()) {
            Event evento = topico.next();

            List<ClientHandler> destinatarios = new ArrayList<>();

            synchronized(this){
                if(evento instanceof SensorEvent){
                    for(ClientHandler c : clientesConectados) {
                        if(c.getClientType() == Type.DECIDER && Objects.equals(c.getArea(), evento.getArea())){
                            destinatarios.add(c);
                        }
                    }
                }else if(evento instanceof HighOrderLevelEvent){
                    for (ClientHandler c : clientesConectados){
                        if(c.getClientType() == Type.ACTUATOR && Objects.equals(c.getArea(),evento.getArea())){
                            destinatarios.add(c);
                        }
                    }
                }
            }

    private synchronized List<ClientHandler> getClientesEventoAtual(Event evento, Type consumidor){
        List<ClientHandler> clientesEventoAtual = new ArrayList<>();
        for(ClientHandler c : clientesConectados){
            if(c.getClientType() == consumidor && Objects.equals(c.getArea(), evento.getArea()) && c.subscribes(evento)){
                clientesEventoAtual.add(c);
            }
        }
        return clientesEventoAtual;
    }

    private Topic getEventTopic(Event evento){
        if(evento instanceof SensorEvent) return topicoSensor;
        if(evento instanceof HighOrderLevelEvent) return topicoOrdens;
        return null;
    }

    private Topic getConsumerTopic(ClientHandler clienteEventoAtual){
        if(clienteEventoAtual.getClientType() == Type.DECIDER) return topicoSensor;
        if(clienteEventoAtual.getClientType() == Type.ACTUATOR) return topicoOrdens;
        return null;
    }

    public synchronized String generateDeviceID(String prefix){
        return prefix + "-" + (numeroProxID++);
    }

    public boolean receptionHandler(ReceptionConfirmationEvent event, ClientHandler client){
        if(event.getStatus().equals("OK") || event.getStatus().equals("TO")){ // TO -> Timeout
            boolean atual = topicoOrdens.confirm(client, event.getEvent());
            if(!atual){
                System.out.println("[IscoT Server] - Confirmação ignorada de [" + client.getDeviceId() + "]: o evento já não está à cabeça do tópico " + topicoOrdens.getNome());
            }else if(event.getStatus().equals("OK")){
                System.out.println("Ordem confirmada pelo: [" + client.getDeviceId() + " | " + event.getArea() + "] " + event);
            }
            return true;
        }
        else if("NOK".equals(status)){
            if(!topicoOrdens.isCurrentEvent(event.getEvent())){
                System.out.println("[IscoT Server] - NOK ignorado de [" + client.getDeviceId() + "]: o evento já não está à cabeça do tópico.");
                return true;
            }
            System.out.print("Ordem não executada pelo: [" + client.getDeviceId() + " | " + event.getArea() + "] Retransmissão: " + event);
        }
        return false;
    }

    // Adiciona evento no servidor a ser tratado (Fase 7)
    // Não é synchronized: o publish pode bloquear (fila cheia) e não pode ficar com o lock do servidor,
    // senão a thread do tópico não consegue escolher os destinatários e esvaziar a fila (deadlock).
    public void addEvent(Event event) throws InterruptedException{
        ClientHandler cliente = null;
        synchronized (this){
            for(ClientHandler c : clientesConectados){
                if(Objects.equals(c.getDeviceId(), event.getDeviceID())){
                    cliente = c;
                    break;
                }
            }
        }
        if(cliente == null){
            System.err.println("[IscoT Server] - Evento rejeitado: dispositivo " + event.getDeviceID() + " não está registado.");
            return;
        }

        if((cliente.getClientType() == Type.SENSOR && event instanceof SensorEvent) || (cliente.getClientType() == Type.DECIDER && event instanceof HighOrderLevelEvent)){
            getEventTopic(event).publish(event);
        }else{
            System.err.println("[IscoT Server] - Evento rejeitado, pois o cliente: " + cliente.getDeviceId() + " (" + cliente.getClientType() + ") não pode lançar um evento " + event.getClass().getSimpleName());
        }
    }

    // Consome evento do servidor (Fase 7)
    public Event consume(ClientHandler client) throws InterruptedException {
        if(client.getClientType() == Type.DECIDER){
            return topicoSensor.consume(client);
        }
        else if(client.getClientType() == Type.ACTUATOR){
            return topicoOrdens.consume(client);
        }
        throw new IllegalStateException("O cliente " + client.getDeviceId() + " não consome eventos.");
    }

    // Registra cliente
    public synchronized void registerClient(ClientHandler client){
        clientesConectados.add(client);
        System.out.println("[IscoT Server] - Cliente registrado com ID: " + client.getDeviceId() + " do tipo " + client.getClientType() + " em " + client.getArea()
        + ". Estão " + clientesConectados.size() + " clientes conectados agora.");
    }

    // Remove cliente
    public synchronized void removeClient(ClientHandler client){
        clientesConectados.remove(client);
        topicoSensor.removeClient(client);
        topicoOrdens.removeClient(client);
        topicoSensor.removeClient(client);
    }


    public static void main(String[] args){
        int port = (args.length > 0) ? Integer.parseInt(args[0]) : PORTO;
        try{
            new IscoTServer(port).startServing();
        } catch (IOException e) {
            System.err.println("[IscoT Server] - Erro no servidor: " + e.getMessage());
        }
    }
}
