(ns gerenciador-de-carteira.handler
  (:require [compojure.core :refer :all]
            [compojure.route :as route]
            [cheshire.core :as json]
            [gerenciador_de_carteira.db :as db]
            [gerenciador_de_carteira.transacoes :as transacoes]
            [clj-http.client :as http]
            [ring.middleware.json :refer [wrap-json-body]]
            [ring.middleware.defaults :refer [wrap-defaults api-defaults]])
  (:import (java.text SimpleDateFormat)))

(defn como-json [conteudo & [status]]
  {:status  (or status 200)
   :headers {"Content-Type" "application/json; charset=utf-8"}
   :body    (json/generate-string conteudo)})

(defn try-api [f]
  (try
    (f)
    (catch Exception e
      (como-json {:erro (.getMessage e)} 500))))

(defroutes app-routes

           (GET "/saldo" []
             (try-api
               (fn []
                 (let [posicoes (db/posicoes-em-carteira)
                       token    "rmRLbt7n1jYnn4R5bL59QX"
                       preco-atual
                       (fn [ticker]
                         (let [url   (str "https://brapi.dev/api/quote/" ticker "?token=" token)
                               resp  (http/get url {:as :json})
                               dado  (get-in resp [:body :results 0])]
                           (:regularMarketPrice dado)))]

                   (como-json
                     ;; utilizamos desestructuring para pegar as chaves ticker e quantidade em posicoes
                     {:saldo   (reduce
                                 (fn [acc {:keys [ticker quantidade]}]
                                   (let [tk    (if (keyword? ticker) (name ticker) (str ticker))
                                         preco (or (preco-atual tk) 0)]
                                     (+ acc (* quantidade preco))))
                                 0
                                 posicoes)
                      :detalhe (map
                                 (fn [{:keys [ticker quantidade]}]
                                   (let [tk    (if (keyword? ticker) (name ticker) (str ticker))
                                         preco (or (preco-atual tk) 0)]
                                     {:ticker     tk
                                      :quantidade quantidade
                                      :preco      preco
                                      :parcial    (* quantidade preco)}))
                                 posicoes)})))))


           (POST "/transacoes" requisicao
             (try-api
               (fn []
                 (let [transacao-base (:body requisicao)]
                   (if (transacoes/valida? transacao-base)
                     (let [{:keys [acao tipo qtd data]} transacao-base]
                       (cond
                         (nil? data)
                         (como-json {:mensagem "Campo 'data' é obrigatório no formato dd/MM/yyyy"} 422)

                         (db/mais-de-2-anos-atras? data)
                         (como-json {:mensagem "Não é permitido registrar operações com mais de 2 anos de retroatividade"} 422)

                         :else
                         (let [token "rmRLbt7n1jYnn4R5bL59QX"
                               dt    (db/data-str->date data)
                               hoje  (db/hoje-date)]
                           (cond
                             (.after dt hoje)
                             (como-json {:mensagem "Data da operação não pode ser futura"} 422)

                             ;; mesma data de hoje: usa preço atual
                             (= (.format (SimpleDateFormat. "dd/MM/yyyy") dt)
                                (.format (SimpleDateFormat. "dd/MM/yyyy") hoje))
                             (let [url   (str "https://brapi.dev/api/quote/" acao "?token=" token)
                                   resp  (http/get url {:as :json})
                                   dados (get-in resp [:body :results 0])
                                   preco (:regularMarketPrice dados)
                                   transacao-completa (assoc transacao-base :valor preco)]
                               (-> (db/registrar transacao-completa)
                                   (como-json 201)))

                             :else
                             ;; data passada até 2 anos: histórico 2y,1d, pega close do dia
                             (let [url   (str "https://brapi.dev/api/quote/" acao
                                              "?range=2y&interval=1d&token=" token)
                                   resp  (http/get url {:as :json})
                                   hist  (get-in resp [:body :results 0 :historicalDataPrice])
                                   fmt   (SimpleDateFormat. "yyyy-MM-dd")
                                   alvo  (some (fn [h]
                                                 (let [epoch (:date h)
                                                       d     (java.util.Date. (* 1000 epoch))
                                                       ds    (.format fmt d)]
                                                   (when (= ds (.format fmt dt))
                                                     h)))
                                               hist)]
                               (if (nil? alvo)
                                 (como-json {:mensagem "Não foi possível encontrar preço histórico — a API externa não possui essa data no intervalo selecionado."} 422)
                                 (let [preco (:close alvo)
                                       transacao-completa (assoc transacao-base :valor preco)]
                                   (-> (db/registrar transacao-completa)
                                       (como-json 201)))))))))
                     ;; aqui só cai se valida? = false
                     (como-json {:mensagem "Requisição inválida"} 422))))))


           (GET "/debug-hist/:ticker" [ticker]
             (try-api
               (fn []
                 (let [token "rmRLbt7n1jYnn4R5bL59QX"
                       url   (str "https://brapi.dev/api/quote/" ticker
                                  "?range=2y&interval=1d&token=" token)
                       resp  (http/get url {:as :json})
                       hist  (get-in resp [:body :results 0 :historicalDataPrice])]
                   (como-json {:qtd (count hist)
                               :primeiro (first hist)
                               :ultimo   (last hist)})))))




           (GET "/transacoes" []
             (try-api
               (fn []
                 (como-json {:transacoes (db/transacoes)}))))


           (GET "/vendas" []
             (try-api
               (fn []
                 (como-json {:transacoes (db/transacoes-do-tipo "venda")}))))

           (GET "/compras" []
             (try-api
               (fn []
                 (como-json {:transacoes (db/transacoes-do-tipo "compra")}))))

           (GET "/acao/:ticker" [ticker]
             (try-api
               (fn []
                 (let [token    "rmRLbt7n1jYnn4R5bL59QX"
                       url      (str "https://brapi.dev/api/quote/" ticker "?token=" token)
                       resposta (http/get url {:as :json})
                       dados    (get-in resposta [:body :results 0])]
                   (if dados
                     (como-json
                       {:ticker       (:symbol dados)
                        :nome         (:longName dados)
                        :ultimo-preco (:regularMarketPrice dados)
                        :maximo       (:regularMarketDayHigh dados)
                        :minimo       (:regularMarketDayLow dados)
                        :abertura     (:regularMarketOpen dados)
                        :fechamento   (:regularMarketPreviousClose dados)
                        :horario      (:regularMarketTime dados)})
                     (como-json {:erro "Ticker não encontrado"} 404))))))

           (GET "/extrato" [de ate]
             (try-api
               (fn []
                 (como-json {:transacoes (db/transacoes-por-periodo de ate)}))))

           (route/not-found "Recurso não encontrado"))

(def app
  (-> (wrap-defaults app-routes api-defaults)
      (wrap-json-body {:keywords? true :bigdecimals? true})))
