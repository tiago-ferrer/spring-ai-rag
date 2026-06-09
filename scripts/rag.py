from sentence_transformers import SentenceTransformer
from sklearn.metrics.pairwise import cosine_similarity

model = SentenceTransformer("all-MiniLM-L6-v2")

#Fase 1 - Indexação: chunks viram vetores e vão para o vector DB
chunks = [
    "Java é a melhor linguagem de programação",
    "A turma ADJT se forma no segundo semestre de 2026",
    "Alunos da ADJT precisam fazer uma prova presencial agendada",
    "Da fase 1 a 4 da ADJT existe um Tech Challenge que tem nota total de 90",
    "A fase 5 o Hackathon vale 90 pontos",
    "A nota final de cada fase é a soma da nota do tech challenge ou hackathon com 10 pontos prova presencial"
]

vetores_chunks = model.encode(chunks)

#Fase 2 Consulta: pergunta vira vetor e busca o chunk mais próximo

# pergunta = input("Digite sua pergunta: ")
pergunta = "Se eu tirei 80 na fase 4 e 10 na presencial, qual a minha nota final?"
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