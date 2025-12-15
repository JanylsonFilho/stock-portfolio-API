(ns gerenciador_de_carteira.db

  (:import (java.text SimpleDateFormat)
           (java.util Calendar Date)))

(def registros
  (atom []))

(defn transacoes []
  @registros)

(defn registrar [transacao]
  (let [colecao-atualizada (swap! registros conj transacao)]
    (merge transacao {:id (count colecao-atualizada)})))

(defn limpar []
  (reset! registros []))

(defn transacoes-do-tipo [tipo]
  (filter #(= tipo (:tipo %)) (transacoes)))


(defn parse-date [s format]
  (try
    (.parse (SimpleDateFormat. format) s)
    (catch Exception _ nil)))

(defn hoje-date []
  (Date.))

(defn data-str->date [s]
  (parse-date s "dd/MM/yyyy"))

(defn mais-de-2-anos-atras? [data-str]
  (let [dt   (data-str->date data-str)
        hoje (hoje-date)]
    (when (and dt hoje)
      (let [cal (Calendar/getInstance)]
        (do
          (.setTime cal hoje)                 ;; coloca o calendário em "hoje"
          (.add cal Calendar/YEAR -2))        ;; volta 2 anos
        (let [limite (.getTime cal)]          ;; pega "hoje - 2 anos" como Date
          (.before dt limite))))))            ;; dt é antes desse limite?


(defn entre? [dt-str inicio fim]
  (let [dt (parse-date dt-str "dd/MM/yyyy")
        ini (parse-date inicio "yyyy-MM-dd")
        fim (parse-date fim "yyyy-MM-dd")]
    (and dt ini fim (not (.before dt ini)) (not (.after dt fim)))))

(defn transacoes-por-periodo [de ate]
  (filter #(entre? (:data %) de ate) @registros))

(defn posicoes-em-carteira []
  (map (fn [[ticker transacoes]]
         (let [compras    (filter #(= "compra" (:tipo %)) transacoes)
               vendas     (filter #(= "venda" (:tipo %)) transacoes)
               qtd-compra (reduce #(+ %1 (:qtd %2)) 0 compras)
               qtd-venda  (reduce #(+ %1 (:qtd %2)) 0 vendas)]
           {:ticker ticker
            :quantidade (- qtd-compra qtd-venda)}))
       (group-by :acao @registros)))


(defn quantidade-em-carteira [acao]
  (let [transacoes-acao (filter #(= (:acao %) acao) @registros)
        compras (filter #(= "compra" (:tipo %)) transacoes-acao)
        vendas (filter #(= "venda" (:tipo %)) transacoes-acao)
        qtd-compra (reduce #(+ %1 (:qtd %2)) 0 compras)
        qtd-venda (reduce #(+ %1 (:qtd %2)) 0 vendas)]
    (- qtd-compra qtd-venda)))


