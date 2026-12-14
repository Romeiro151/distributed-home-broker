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

    // Um tópico por tipo de evento: cada um tem a sua fila bloqueante, o seu latch e a sua thread
    private final Topic topicoSensor = new Topic("SENSOR", Type.DECIDER, 20);
    private final Topic topicoOrdens = new Topic("HIGHLEVEL", Type.ACTUATOR, 20);

    public IscoTServer(int porto){
        this.porto = porto;
    }

    public void startServing() throws IOException {

        iniciarThreadTopic(topicoSensor);
        iniciarThreadTopic(topicoOrdens);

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

    private void iniciarThreadTopic(Topic t) {
        Thread thread = new Thread(() -> {
            try{
                processTopic(t);
            } catch (InterruptedException e){
                Thread.currentThread().interrupt();
            }
        }, "Topico-" + t.getNome());
        thread.start();
    }

    private void processTopic(Topic t) throws InterruptedException {
        while(!Thread.currentThread().isInterrupted()) {
            Event evento = t.proximoEvento();                        // bloqueia se a fila estiver vazia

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
                        if(c.getClientType() == Type.ACTUATOR && Objects.equals(c.getArea(),evento.getArea())
                                && c.getTipoOrdem() == ((HighOrderLevelEvent) evento).getTipoOrdem()){
                            destinatarios.add(c);
                        }
                    }
                }
            }

            if(destinatarios.isEmpty()){
                System.out.println("[Tópico " + t.getNome() + "] Sem clientes subscritos, evento descartado: " + evento);
                continue;
            }

            ModifiedCountDownLatch latch = new ModifiedCountDownLatch(destinatarios.size());
            t.iniciar(evento, destinatarios, latch);
            latch.await(TEMPO_ESPERA_COUNTDOWN);
            t.terminar();
        }
    }


    // Gera o ID para o cliente conectado e incrementa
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
            }else{
                System.out.println("Timeout - [" + client.getDeviceId() + " | " + event.getArea() + "] não executou em nenhum momento a ordem: " + event.getEvent());
            }
            return true;
        }
        else if(event.getStatus().equals("NOK")){
            if(!topicoOrdens.isEventoAtual(event.getEvent())){
                // O evento já saiu da fila: não vale a pena retransmitir
                System.out.println("[IscoT Server] - NOK ignorado de [" + client.getDeviceId() + "]: o evento já não está à cabeça do tópico " + topicoOrdens.getNome());
                return true;
            }
            System.out.println("Ordem não executada pelo: [" + client.getDeviceId() + " | " + event.getArea() + "] Retransmissão: " + event);
        }
        return false;
    }

    // Adiciona evento no servidor a ser tratado (Fase 7)
    public void addEvent(Event event) throws InterruptedException {
        ClientHandler cliente = null;
        synchronized(clientesConectados){    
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

        if(!((cliente.getClientType() == Type.SENSOR && event instanceof SensorEvent) || (cliente.getClientType() == Type.DECIDER && event instanceof HighOrderLevelEvent))){
            System.err.println("[IscoT Server] - Evento rejeitado, pois o cliente: " + cliente.getDeviceId() + " (" + cliente.getClientType() + ") não pode lançar um evento " + event.getClass().getSimpleName());
            return;
        }

        //Adicionar event no respetivo topico
        if(cliente.getClientType() == Type.SENSOR){
            topicoSensor.addEvent(event);
        }
        else if(cliente.getClientType() == Type.DECIDER){
            topicoOrdens.addEvent(event);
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
