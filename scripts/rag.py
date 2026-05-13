from sentence_transformers import SentenceTransformer
from sklearn.metrics.pairwise import cosine_similarity

model = SentenceTransformer("all-MiniLM-L6-v2")

#Fase 1 - Indexação: chunks viram vetores e vão para o vector DB
chunks = [
    "Java é a melhor linguagem de programção",
    "A turma 2TDSPS se forma no meio de 2026",
    "O sexto CP de Java Advanced vai acontecer dia 20/05",
    "A disciplina de Java Advanced tem duração de um ano e seis CPs"
]

vetores_chunks = model.encode(chunks)

#Fase 2 Consulta: pergunta vira vetor e busca o chunk mais próximo

pergunta = input("Digite sua pergunta: ")
vetor_pergunta = model.encode([pergunta])

print(f"Vetor pergunta: {vetor_pergunta}")

# Papel do vector db, aqui representando pelos db em memoria
similaridades = cosine_similarity(vetor_pergunta, vetores_chunks)[0]

print(f"Pergunta: {pergunta}")
for i, (chunk,score) in enumerate(zip(chunks, similaridades)):
    print(f"[{score:.2f}] {chunk}")

top2_indices = similaridades.argsort()[::-1][:2]
chunks_mais_relevantes = [chunks[i] for i in top2_indices]
contexto = "\n  ".join(chunks_mais_relevantes)

print(f"\nChunks enviados para o LLM:")
for chunk in chunks_mais_relevantes:
    print(f" -> {chunk}")

prompt = f"""
  Responda a pergunta com base apenas no contexto abaixo.
  Se a resposta não estiver no contexto, diga que você não tem as informações necessarias para chegar a resposta.

  Contexto:
  {contexto}
  
  Pergunta:
  {pergunta}
"""

print(f"Prompt enviado para o LLM:\n{prompt}")