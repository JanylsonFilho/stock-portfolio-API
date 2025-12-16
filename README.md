# Stock Portfolio Manager (Clojure)

This is a backend project developed to study Clojure and functional programming concepts. It consists of a REST API to manage a stock portfolio (buys, sells, and balance calculation) and a CLI (Command Line Interface) to interact with the system.

The application integrates with an external API (Brapi) to fetch real-time and historical stock prices for the Brazilian market (B3).

## Technologies & Libraries

* **Language:** Clojure 1.10
* **Build Tool:** Leiningen
* **Web Server:** Ring (Jetty Adapter)
* **Routing:** Compojure
* **JSON Handling:** Cheshire
* **HTTP Client:** clj-http
* **External Data:** Brapi API (for stock quotes)

## Features

* **Transaction Registration:** Records Buy and Sell operations.

  * Validates input data.
  * Fetches historical prices automatically if the transaction date is in the past (limit of 2 years).
  * Fetches current prices if the transaction is from today.
* **Portfolio Balance:** Calculates the total value of the portfolio based on current market prices.
* **Position Details:** Shows quantity, average price (logic simplified), and current value per asset.
* **Statement:** Filters transactions by period or type (buy/sell).
* **CLI:** A terminal interface to interact with the API without needing Postman or Curl.
* **Persistence:** In-memory (Atom). Note: Data is reset when the application restarts.

## How to Run

### Prerequisites

* Java (JDK 8 or higher)
* Leiningen installed

### 1. Starting the API Server

Open a terminal in the project root and run:

```bash
lein ring server
```

The server will start at [http://localhost:3000](http://localhost:3000).

### 2. Running the CLI (Client)

With the server running, open a new terminal tab or window and run:

```bash
lein run -m gerenciador-de-carteira.cli
```

Follow the on-screen menu to consult stocks, register transactions, and view your balance.

## API Endpoints

If you prefer to test via Curl or Postman:

* **GET /saldo**: Returns total balance and breakdown by asset.
* **POST /transacoes**: Registers a transaction.

  * Body: `{ "tipo": "compra", "acao": "PETR4", "qtd": 100, "data": "dd/MM/yyyy" }`
* **GET /transacoes**: Lists all transactions.
* **GET /extrato?de=dd/MM/yyyy&ate=dd/MM/yyyy**: Statement by period.
* **GET /acao/:ticker**: Returns market data for a specific stock.

---

# Gerenciador de Carteira de Ações

Este é um projeto de backend desenvolvido para estudo da linguagem Clojure e conceitos de programação funcional. O sistema consiste em uma API REST para gerenciar uma carteira de ações (compras, vendas e cálculo de saldo) e uma CLI (Interface de Linha de Comando) para interagir com o sistema.

A aplicação integra com uma API externa (Brapi) para buscar cotações em tempo real e preços históricos do mercado brasileiro (B3).

## Tecnologias e Bibliotecas

* **Linguagem:** Clojure 1.10
* **Ferramenta de Build:** Leiningen
* **Servidor Web:** Ring (Jetty Adapter)
* **Roteamento:** Compojure
* **Manipulação de JSON:** Cheshire
* **Cliente HTTP:** clj-http
* **Dados Externos:** Brapi API (para cotações)

## Funcionalidades

* **Registro de Transações:** Registra operações de Compra e Venda.

  * Validação de dados de entrada.
  * Busca automática do preço histórico se a data for passada (limite de 2 anos).
  * Busca do preço atual se a data for a de hoje.
* **Saldo da Carteira:** Calcula o valor total da carteira baseado na cotação atual dos ativos.
* **Detalhamento de Posição:** Mostra quantidade, preço médio (lógica simplificada) e valor parcial por ativo.
* **Extrato:** Filtragem de transações por período ou tipo.
* **CLI:** Interface via terminal para uso da API sem necessidade de Postman ou Curl.
* **Persistência:** Em memória (Atom). Nota: Os dados são perdidos ao reiniciar a aplicação.

## Como Executar

### Pré-requisitos

* Java (JDK 8 ou superior)
* Leiningen instalado

### 1. Iniciando o Servidor da API

Abra um terminal na raiz do projeto e execute:

```bash
lein ring server
```

O servidor iniciará em [http://localhost:3000](http://localhost:3000).

### 2. Executando a CLI (Cliente)

Com o servidor rodando, abra uma nova aba ou janela no terminal e execute:

```bash
lein run -m gerenciador-de-carteira.cli
```

Siga o menu interativo para consultar ações, registrar operações e visualizar o saldo.

## Endpoints da API

Caso prefira testar via Curl ou Postman:

* **GET /saldo**: Retorna o saldo total e detalhado por ativo.
* **POST /transacoes**: Registra uma transação.

  * Body: `{ "tipo": "compra", "acao": "PETR4", "qtd": 100, "data": "dd/MM/yyyy" }`
* **GET /transacoes**: Lista todas as transações.
* **GET /extrato?de=dd/MM/yyyy&ate=dd/MM/yyyy**: Extrato por período.
* **GET /acao/:ticker**: Retorna dados de mercado de uma ação específica.
