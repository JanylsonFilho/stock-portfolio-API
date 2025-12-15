(ns gerenciador-de-carteira.cli
  (:require [clojure.string :as str]
            [clj-http.client :as http]
            [cheshire.core :as json]))

(def base-url "http://localhost:3000")

;; ==================== UTILITÁRIOS ====================

(defn ler-string [label]
  (print label)
  (flush)
  (str/trim (read-line)))

(defn ler-int [label]
  (letfn [(aux []
            (print label)
            (flush)
            (try
              (Integer/parseInt (str/trim (read-line)))
              (catch NumberFormatException _
                (println "Valor inválido. Digite um número inteiro.")
                (aux))))]   ;; recursão de cauda
    (aux)))

(defn limpar-tela []
  (print "\033[H\033[2J")
  (flush))

(defn formatar-horario
  "Formata timestamp ISO simples, ex: 2025-12-05T21:13:44.000Z -> 2025-12-05 21:13:44"
  [timestamp-iso]
  (if (str/blank? timestamp-iso)
    "N/D"
    (-> timestamp-iso
        (str/replace "T" " ")
        (str/replace #"\.000Z" ""))))

(defn ddMMyyyy->yyyyMMdd [s]
  ;; entrada dd/MM/yyyy -> saida yyyy-MM-dd
  (let [[d m a] (str/split s #"/")]
    (str a "-" m "-" d)))

;; ==================== MENU / TOPO ====================

(def sugestao-tickers ["PETR4" "VALE3" "ITUB4" "BBDC4" "ABEV3"])

(defn carregar-acoes-menu
  "Retorna lista de mapas {:ticker :preco} para os tickers sugeridos."
  [tickers]
  (letfn [(aux [ts acc]
            (if (empty? ts)
              (reverse acc)
              (let [t (first ts)
                    resultado (try
                                (let [resp  (http/get (str base-url "/acao/" t) {:as :json})
                                      dados (:body resp)]
                                  {:ticker t
                                   :preco  (:ultimo-preco dados)})
                                (catch Exception _
                                  {:ticker t :preco 0.0}))]
                (recur (rest ts) (conj acc resultado)))))]
    (aux tickers [])))

(defn imprimir-acoes-menu [acoes]
  (println "Top 5 ações (preços aproximados)")
  (println "Ticker   Último preço")
  (println "----------------------------")
  (letfn [(aux [xs]
            (when (seq xs)
              (let [a (first xs)]
                (println (format "%-6s  R$ %8.2f"
                                 (:ticker a)
                                 (double (:preco a)))))
              (recur (rest xs))))]
    (aux acoes))
  (println))

(defn mostrar-menu []
  (limpar-tela)
  (println "====================================")
  (println "        GERENCIADOR DE CARTEIRA     ")
  (println "====================================")
  (println)
  (imprimir-acoes-menu (carregar-acoes-menu sugestao-tickers))
  (println "[1] Consultar ação       [4] Extrato")
  (println "[2] Registrar COMPRA     [5] Saldo")
  (println "[3] Registrar VENDA      [6] Sair")
  (println))

(defn ler-opcao []
  (print "Digite sua opção [1-6]: ")
  (flush)
  (str/trim (read-line)))

;; ==================== 1) CONSULTAR AÇÃO ====================

(defn consultar-acao []
  (limpar-tela)
  (println "=== CONSULTAR AÇÃO ===")
  (let [ticker (-> (ler-string "Ticker (ex: PETR4): ") str/upper-case)
        url    (str base-url "/acao/" ticker)]
    (println "\nBuscando dados...")
    (try
      (let [resp  (http/get url {:as :json})
            dados (:body resp)]
        (println)
        (println "Ticker:     " (:ticker dados))
        (println "Nome:       " (:nome dados))
        (println (format "Último:      R$ %.2f" (double (:ultimo-preco dados))))
        (println (format "Máximo dia:  R$ %.2f" (double (:maximo dados))))
        (println (format "Mínimo dia:  R$ %.2f" (double (:minimo dados))))
        (println (format "Abertura:    R$ %.2f" (double (:abertura dados))))
        (println (format "Fechamento:  R$ %.2f" (double (:fechamento dados))))
        (println "Horário:    " (formatar-horario (:horario dados))))
      (catch Exception e
        (println "Erro ao consultar ação:" (.getMessage e))))
    (println "\nPressione Enter para voltar ao menu...")
    (read-line)))

;; ==================== 2/3) REGISTRAR COMPRA/VENDA ====================

(defn registrar-transacao [tipo]
  (limpar-tela)
  (println (str "=== REGISTRAR " (str/upper-case tipo) " ==="))
  (let [acao  (-> (ler-string "Ticker (ex: PETR4): ") str/upper-case)
        qtd   (ler-int "Quantidade: ")
        data  (ler-string "Data (dd/MM/yyyy): ")
        corpo {:tipo tipo
               :acao acao
               :qtd  qtd
               :data data}
        url   (str base-url "/transacoes")]
    (println "\nEnviando transação...")
    (try
      (let [resp (http/post url {:content-type :json
                                 :accept       :json
                                 :as           :json
                                 :throw-exceptions false
                                 :body         (json/generate-string corpo)})]
        (cond
          (= 201 (:status resp))
          (do
            (println "Transação registrada com sucesso.")
            (println "Resposta do servidor:")
            (println (:body resp)))

          (= 422 (:status resp))
          (if (= tipo "venda")
            (println "Você não tem esse ativo, logo não é possível vender.")
            (println "Requisição inválida (422)."))

          :else
          (println "Erro ao registrar transação. Código HTTP:" (:status resp))))
      (catch Exception e
        (println "Erro ao registrar transação:" (.getMessage e))))
    (println "\nPressione Enter para voltar ao menu...")
    (read-line)))

(defn registrar-compra [] (registrar-transacao "compra"))
(defn registrar-venda [] (registrar-transacao "venda"))

;; ==================== 4) EXTRATO ====================

(defn imprimir-transacao [t]
  (println (format "%-10s | %-7s | %-6s | %4d | R$ %10.2f"
                   (:data t)
                   (str/upper-case (:tipo t))
                   (:acao t)
                   (:qtd t)
                   (double (:valor t)))))

(defn imprimir-transacoes [ts]
  (if (seq ts)
    (do
      (imprimir-transacao (first ts))
      (recur (rest ts)))
    (println "Mais nenhuma transação encontrada.")))

(defn extrato-por-periodo []
  (limpar-tela)
  (println "=== EXTRATO POR PERÍODO ===")
  (let [de-user  (ler-string "Data inicial (dd/MM/yyyy): ")
        ate-user (ler-string "Data final   (dd/MM/yyyy): ")
        de       (ddMMyyyy->yyyyMMdd de-user)
        ate      (ddMMyyyy->yyyyMMdd ate-user)
        url      (str base-url "/extrato?de=" de "&ate=" ate)]
    (println "\nBuscando extrato...")
    (try
      (let [resp       (http/get url {:as :json})
            body       (:body resp)
            transacoes (or (:transacoes body) [])]
        (println)
        (println "Data       | Tipo    | Ação   | Qtd | Valor")
        (println "-----------+---------+--------+-----+-----------")
        (imprimir-transacoes transacoes))
      (catch Exception e
        (println "Erro ao buscar extrato:" (.getMessage e))))
    (println "\nPressione Enter para voltar...")
    (read-line)))

(defn extrato-por-tipo [tipo]
  (limpar-tela)
  (println (str "=== EXTRATO DE " (str/upper-case tipo) " ==="))
  (let [url (str base-url "/" tipo "s")]          ;; /compras ou /vendas
    (println "\nBuscando extrato...")
    (try
      (let [resp       (http/get url {:as :json})
            body       (:body resp)
            transacoes (or (:transacoes body) [])]
        (println)
        (println "Data       | Tipo    | Ação   | Qtd | Valor")
        (println "-----------+---------+--------+-----+-----------")
        (imprimir-transacoes transacoes))
      (catch Exception e
        (println "Erro ao buscar extrato:" (.getMessage e))))
    (println "\nPressione Enter para voltar...")
    (read-line)))

(defn extrato-todos []
  (limpar-tela)
  (println "=== TODAS AS TRANSAÇÕES ===")
  (let [url (str base-url "/transacoes")]
    (println "\nBuscando extrato...")
    (try
      (let [resp       (http/get url {:as :json})
            body       (:body resp)
            transacoes (or (:transacoes body) [])]
        (println)
        (println "Data       | Tipo    | Ação   | Qtd | Valor")
        (println "-----------+---------+--------+-----+-----------")
        (imprimir-transacoes transacoes))
      (catch Exception e
        (println "Erro ao buscar extrato:" (.getMessage e))))
    (println "\nPressione Enter para voltar...")
    (read-line)))

(defn menu-extrato []
  (limpar-tela)
  (println "=== EXTRATO ===")
  (println "[1] Por período (data inicial/final)")
  (println "[2] Somente compras")
  (println "[3] Somente vendas")
  (println "[4] Todas as transações")
  (println "[5] Voltar")
  (println)
  (let [op (ler-string "Escolha uma opção [1-5]: ")]
    (cond
      (= op "1") (do (extrato-por-periodo) (menu-extrato))
      (= op "2") (do (extrato-por-tipo "compra") (menu-extrato))
      (= op "3") (do (extrato-por-tipo "venda")  (menu-extrato))
      (= op "4") (do (extrato-todos)            (menu-extrato))
      :else      nil)))

;; ==================== 5) SALDO ====================

(defn imprimir-posicao [p]
  (println (format "%-6s | %10d | R$ %8.2f | R$ %10.2f"
                   (:ticker p)
                   (:quantidade p)
                   (double (:preco p))
                   (double (:parcial p)))))

(defn imprimir-posicoes [ps]
  (when (seq ps)
    (imprimir-posicao (first ps))
    (recur (rest ps))))

(defn exibir-saldo []
  (limpar-tela)
  (println "=== SALDO DA CARTEIRA ===")
  (let [url (str base-url "/saldo")]
    (println "\nCalculando saldo...")
    (try
      (let [resp    (http/get url {:as :json})
            corpo   (:body resp)
            saldo   (:saldo corpo)
            detalhe (or (:detalhe corpo) [])]
        (println)
        (println (format "Saldo total aproximado: R$ %.2f" (double saldo)))
        (println)
        (println "Ticker | Quantidade |   Preço |    Parcial")
        (println "-------+------------+---------+------------")
        (imprimir-posicoes detalhe))
      (catch Exception e
        (println "Erro ao obter saldo:" (.getMessage e))))
    (println "\nPressione Enter para voltar ao menu...")
    (read-line)))

;; ==================== LOOP PRINCIPAL ====================

(defn tratar-opcao [op]
  (cond
    (= op "1") (consultar-acao)
    (= op "2") (registrar-compra)
    (= op "3") (registrar-venda)
    (= op "4") (menu-extrato)
    (= op "5") (exibir-saldo)
    (= op "6") :sair
    :else      (println "Opção inválida. Tente novamente.")))

(defn executar-menu []
  (mostrar-menu)
  (let [op        (ler-opcao)
        resultado (tratar-opcao op)]
    (when (not= resultado :sair)
      (recur))))

(defn -main [& _]
  (println "Iniciando Gerenciador de Carteira (CLI)...")
  (executar-menu))