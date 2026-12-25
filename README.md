# Distributed Home Broker (IscoT)

A distributed publish/subscribe broker for a smart home, written in Java with plain TCP sockets and concurrency primitives built from scratch. Sensors publish readings, deciders turn those readings into orders, and actuators execute the orders and confirm them back to the server.

Developed for the *Concurrent and Parallel Programming* course at ISCTE-IUL.

## Contents

- [Highlights](#highlights)
- [Architecture](#architecture)
- [Life of an event](#life-of-an-event)
- [Concurrency design](#concurrency-design)
- [Reliability](#reliability)
- [Security](#security)
- [Devices and rules](#devices-and-rules)
- [Getting started](#getting-started)
- [Project structure](#project-structure)
- [Known limitations](#known-limitations)
- [What this project taught](#what-this-project-taught)

## Highlights

- **No `java.util.concurrent`.** The bounded blocking queue and the countdown latch with timeout are implemented with `synchronized`, `wait()` and `notifyAll()`.
- **Topic-based routing.** Readings and orders travel through separate topics, each with its own queue and dispatcher thread, so one does not block the other's queue.
- **Confirmed orders.** Actuators answer `OK` or `NOK`, and a `NOK` triggers a retransmission.
- **Protection against ID forging.** The server assigns every ID and rejects events that carry the ID of another client.
- **Graphical clients.** Sensors are Swing sliders, and actuators show their state and a log of actions.

## Architecture

```mermaid
flowchart LR
    S[Sensors] -->|readings| T1
    subgraph Server[IscoT Server]
        T1[Topic SENSOR]
        T2[Topic HIGHLEVEL]
    end
    T1 -->|same area| D[Deciders]
    D -->|orders| T2
    T2 -->|same area and order type| A[Actuators]
    A -->|OK or NOK| T2
```

Every device is a separate process that connects to the server over TCP and exchanges serialized Java objects.

| Component | Role |
| :--- | :--- |
| `IscoTServer` | Accepts connections, assigns IDs, validates events and chooses who receives them |
| `ClientHandler` | One thread per client. Deciders and actuators get a second thread that delivers events to them |
| `Topic` | Holds a queue of up to 20 events and tracks who still has to receive or confirm the current one |
| `Client` | Base class of all devices: connection, registration, sending and receiving |

## Life of an event

```mermaid
sequenceDiagram
    participant S as Temperature sensor
    participant B as Server
    participant D as AC decider
    participant A as Air conditioning
    S->>B: Register (SENSOR, Kitchen)
    B-->>S: Assigned ID
    S->>B: Reading of 35 ºC
    B->>D: Reading of 35 ºC
    D->>B: Order to cool
    B->>A: Order to cool
    A-->>B: OK
```

1. A client connects and sends a `RegistrationEvent` with its type and area. Actuators also say which type of order they want.
2. The server replies with a unique ID, such as `SENSOR-3`.
3. A reading enters the `SENSOR` topic and is delivered to every decider in the same area.
4. The decider applies its rule and publishes an order.
5. The order enters the `HIGHLEVEL` topic and is delivered to the actuators with the same area and order type.
6. Each actuator executes the order and confirms it. The topic then moves on to the next event.

If nobody is subscribed to an event, it is logged and discarded.

## Concurrency design

| Primitive | How it works | Where it is used |
| :--- | :--- | :--- |
| `BlockingQueue` | `put` waits while the queue is full, and `take` waits while it is empty | One per topic, between the client threads and the dispatcher |
| `ModifiedCountDownLatch` | `await` returns when the count reaches zero or the time runs out | Makes the dispatcher wait for all recipients of an event |
| `Topic` monitor | Every change to the current event goes through the same lock | Prevents races between delivery, confirmation and disconnection |

Some details that matter:

- All waits are inside `while` loops, so a thread checks its condition again after waking up.
- The latch recalculates the remaining time after each wake-up, so early wake-ups do not extend the timeout.
- Writes to a client's output stream are synchronized, because two threads can write to the same client.
- When a client disconnects, it is removed from the topics and the latch is released, so the others do not wait for it.

## Reliability

- **`OK`:** the order was executed, and the actuator is removed from the waiting list.
- **`NOK`:** the order failed. The server sends it again, up to 10 times, while it is still the current event.
- **Timeout:** the dispatcher waits at most 3 seconds for each event, so a slow or silent device cannot block the topic forever.
- **Late confirmations:** a confirmation for an event that is no longer the current one is recognised and ignored.

## Security

The server does not trust what clients say about themselves:

- **Registration first.** A connection whose first message is not a valid registration is refused.
- **IDs come from the server.** Each connection is tied to the ID it was given.
- **No ID forging.** If an event carries an ID different from the one of its connection, it is rejected.
- **Type checks.** Sensors can only publish readings, deciders can only publish orders, and only actuators can confirm them. A sensor that tries to send an order is rejected.

## Devices and rules

| Sensor | Range | Decider | Rule | Actuator |
| :--- | :--- | :--- | :--- | :--- |
| `TemperatureSensor` | 0 to 50 ºC | `AirConditioningDecider` | 30 ºC or more: cool. Below 16 ºC: heat. Otherwise: fan if humidity is above 60%, or off | `AirConditioning` |
| `HumiditySensor` | 0 to 100% | `VentilatorDecider` | On above 60% | `Ventilator` |
| `LightSensor` | 0 to 200 lux | `LightDecider` | Up to 20: 100% intensity. Up to 40: 50%. Above 40: off | `Light` |
| `GroundMoistureSensor` | 0 to 100% | `IrrigationDecider` | On at 40% or below | `Irrigation` |

Available areas: `Kitchen`, `WC`, `LivingRoom`, `BedRoom` and `Garden`.

## Getting started

**Requirements:** JDK 16 or later. No external libraries are needed. The project can also be imported directly into Eclipse.

**1. Clone**

```bash
git clone https://github.com/Romeiro151/distributed-home-broker.git
cd distributed-home-broker
```

**2. Compile**

Linux or macOS:

```bash
javac -encoding UTF-8 -d bin $(find src -name "*.java")
```

Windows (PowerShell):

```powershell
javac -encoding UTF-8 -d bin (Get-ChildItem src -Recurse -Filter *.java).FullName
```

**3. Start the server.** The default port is 8080, and another one can be given as an argument.

```bash
java -cp bin iscot.server.IscoTServer
```

**4. Start the clients**, each in its own terminal, with `<host> <port> <area>`:

```bash
java -cp bin iscot.client.decider.AirConditioningDecider localhost 8080 Kitchen
java -cp bin iscot.client.actuator.AirConditioning localhost 8080 Kitchen
java -cp bin iscot.client.sensor.TemperatureSensor localhost 8080 Kitchen
```

## Project structure

```
src/iscot/
├── server/                       IscoTServer, ClientHandler, Topic
├── client/
│   ├── Client.java               Base class of all devices
│   ├── sensor/                   Temperature, humidity, light and ground moisture
│   ├── decider/                  Rules that turn readings into orders
│   ├── actuator/                 Air conditioning, light, ventilator and irrigation
│   └── gui/                      Swing sliders and icons
├── event/                        Serializable event hierarchy
├── enums/                        Areas, client types, order types and AC modes
├── BlockingQueue.java            Bounded blocking queue
└── ModifiedCountDownLatch.java   Countdown latch with timeout
```

## Known limitations

This is an academic project, meant to run on a trusted network:

- Clients are identified but not authenticated: anyone who can reach the server can register as any type of device.
- Traffic is not encrypted. TLS would be the natural next step.
- Messages use Java serialization, which is unsafe with untrusted clients. A format such as JSON with strict validation, or deserialization filters, would reduce that risk.
- Events are kept only in memory, so they are lost if the server stops.
- An order that is not confirmed within 3 seconds is not queued again.

## What this project taught

- How to share state between many threads without race conditions, by always protecting it with the same lock.
- How blocking queues and latches work on the inside, by building them instead of only using them.
- That "delivered" is hard to define when clients can fail, answer late or lie about who they are.
