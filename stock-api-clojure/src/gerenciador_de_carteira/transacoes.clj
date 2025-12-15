(ns gerenciador_de_carteira.transacoes
  (:require [gerenciador_de_carteira.db :as db]
            [clojure.string :as str]))

(defn valida? [transacao]
  (let [{:keys [ tipo acao qtd data]} transacao
        campos-basicos-ok (and (contains? transacao :tipo)
                               (or (= "compra" tipo)
                                   (= "venda" tipo))
                               (contains? transacao :acao)
                               (string? acao)
                               (not (str/blank? acao))
                               (contains? transacao :qtd)
                               (number? qtd)
                               (pos? qtd)
                               (contains? transacao :data)
                               (string? data)
                               (not (str/blank? data)))]
    (and campos-basicos-ok
         (or (= tipo "compra")
             (let [qtd-atual (db/quantidade-em-carteira acao)]
               (>= qtd-atual qtd))))))