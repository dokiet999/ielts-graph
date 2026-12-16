"""Writing Task 2 prompts by band tier (original prompts in the IELTS style).

(key, tier, task, topic, question). The question is what the grader sees; the instruction adds the usual
"You should spend about 40 minutes..." lines.
"""

NEW = [
    # ---- below 4.0: familiar, concrete topics, one opinion question
    ("w2_b0_uniform", "B0", "QT_W2_OPINION", "TOPIC_EDUCATION",
     "Some people think that all children should wear a school uniform. Do you agree or disagree?"),
    ("w2_b0_phone", "B0", "QT_W2_OPINION", "TOPIC_TECHNOLOGY",
     "Many young children have their own mobile phone. Is this a good thing or a bad thing?"),
    ("w2_b0_sport", "B0", "QT_W2_OPINION", "TOPIC_HEALTH",
     "Some people say that everyone should do some sport every day. Do you agree or disagree?"),
    ("w2_b0_city_job", "B0", "QT_W2_OPINION", "TOPIC_WORK",
     "It is better to work in a big city than in a small town. Do you agree or disagree?"),
    ("w2_b0_bicycle", "B0", "QT_W2_OPINION", "TOPIC_ENVIRONMENT",
     "Some people think that more people should go to work or school by bicycle. Do you agree or disagree?"),
    ("w2_b0_family_dinner", "B0", "QT_W2_OPINION", "TOPIC_SOCIETY",
     "Some people think that families should eat dinner together every day. Do you agree or disagree?"),

    # ---- 4.0-5.0: everyday life, one part, clear ideas
    ("w2_b1_social_media", "B1", "QT_W2_ADV_DISADV", "TOPIC_TECHNOLOGY",
     "More and more people use social media every day. What are the advantages and disadvantages of this?"),
    ("w2_b1_fast_food", "B1", "QT_W2_OPINION", "TOPIC_HEALTH",
     "Fast food is becoming more popular. Some people think that the government should make fast food more "
     "expensive. Do you agree or disagree?"),
    ("w2_b1_gap_year", "B1", "QT_W2_ADV_DISADV", "TOPIC_EDUCATION",
     "Some students take a year off between school and university to work or travel. What are the advantages "
     "and disadvantages of this?"),
    ("w2_b1_company_size", "B1", "QT_W2_OPINION", "TOPIC_WORK",
     "Some people think that it is better to work for a large company than for a small one. Do you agree or "
     "disagree?"),
    ("w2_b1_plastic_bags", "B1", "QT_W2_OPINION", "TOPIC_ENVIRONMENT",
     "Some people say that shops should stop giving plastic bags to customers. Do you agree or disagree?"),
    ("w2_b1_travel_young", "B1", "QT_W2_OPINION", "TOPIC_GLOBALISATION",
     "Some people think that young people should travel to other countries before they start working. Do you "
     "agree or disagree?"),

    # ---- 5.5-6.0: common social topics, two-part questions
    ("w2_b2_local_language", "B2", "QT_W2_DISCUSSION", "TOPIC_GLOBALISATION",
     "Some people think that English is enough to communicate with people from other countries, while others "
     "believe it is important to learn the local language when living abroad. Discuss both views and give your "
     "own opinion."),
    ("w2_b2_youth_crime", "B2", "QT_W2_PROBLEM_SOLUTION", "TOPIC_CRIME",
     "In many cities, the number of crimes committed by teenagers is increasing. What are the causes of this "
     "problem, and what can be done to solve it?"),
    ("w2_b2_home_office", "B2", "QT_W2_DISCUSSION", "TOPIC_WORK",
     "Some people believe that working from home is better for employees, while others think that working in "
     "an office is more effective. Discuss both views and give your own opinion."),
    ("w2_b2_screen_time", "B2", "QT_W2_PROBLEM_SOLUTION", "TOPIC_TECHNOLOGY",
     "Many people now spend several hours a day looking at screens. What problems does this cause, and what "
     "can be done to reduce screen time?"),
    ("w2_b2_online_doctor", "B2", "QT_W2_ADV_DISADV", "TOPIC_HEALTH",
     "In some countries, people can now see a doctor online instead of visiting a clinic. Do the advantages of "
     "this outweigh the disadvantages?"),
    ("w2_b2_life_skills", "B2", "QT_W2_DISCUSSION", "TOPIC_EDUCATION",
     "Some people think that schools should teach practical skills such as cooking and managing money, while "
     "others believe schools should focus on academic subjects. Discuss both views and give your own opinion."),

    # ---- 6.5-7.0: policy questions with several stakeholders
    ("w2_b3_wealth_gap", "B3", "QT_W2_TWO_PART", "TOPIC_SOCIETY",
     "In many countries, the gap between the rich and the poor is growing. Why is this happening, and what "
     "measures could governments take to reduce this gap?"),
    ("w2_b3_individual_action", "B3", "QT_W2_DISCUSSION", "TOPIC_ENVIRONMENT",
     "Some people argue that individuals can do little to protect the environment and that only governments and "
     "large companies can make a real difference. Others believe that individual action is essential. Discuss "
     "both views and give your own opinion."),
    ("w2_b3_global_brands", "B3", "QT_W2_TWO_PART", "TOPIC_GLOBALISATION",
     "International companies are opening branches in more and more countries. How does this affect local "
     "businesses, and is it a positive or negative development overall?"),
    ("w2_b3_prison_terms", "B3", "QT_W2_DISCUSSION", "TOPIC_CRIME",
     "Some people think that the best way to reduce crime is to give longer prison sentences. Others believe "
     "that there are more effective ways. Discuss both views and give your own opinion."),
    ("w2_b3_child_obesity", "B3", "QT_W2_PROBLEM_SOLUTION", "TOPIC_HEALTH",
     "Obesity among children is rising in many countries. What are the main causes of this problem, and what "
     "should parents, schools and governments do to address it?"),
    ("w2_b3_ai_investment", "B3", "QT_W2_OPINION", "TOPIC_TECHNOLOGY",
     "Governments should spend more money on developing artificial intelligence than on supporting traditional "
     "industries. To what extent do you agree or disagree?"),

    # ---- 7.5+: abstract questions with trade-offs
    ("w2_b4_sentencing", "B4", "QT_W2_DISCUSSION", "TOPIC_CRIME",
     "Some argue that the punishment for a crime should depend only on how serious the crime is, while others "
     "think that the personal circumstances of the offender should also be taken into account. Discuss both "
     "views and give your own opinion."),
    ("w2_b4_public_health_laws", "B4", "QT_W2_OPINION", "TOPIC_SOCIETY",
     "Laws that protect public health, such as bans on smoking in public places, limit the freedom of "
     "individuals. To what extent is it acceptable for governments to restrict personal choices for the "
     "benefit of society?"),
    ("w2_b4_data_privacy", "B4", "QT_W2_TWO_PART", "TOPIC_TECHNOLOGY",
     "Technology companies collect large amounts of personal data in exchange for free services. Is this a fair "
     "exchange, and who should be responsible for protecting personal privacy?"),
    ("w2_b4_growth_environment", "B4", "QT_W2_OPINION", "TOPIC_ENVIRONMENT",
     "Some economists argue that economic growth and environmental protection can never be achieved at the "
     "same time. To what extent do you agree or disagree?"),
    ("w2_b4_university_funding", "B4", "QT_W2_DISCUSSION", "TOPIC_EDUCATION",
     "Some believe that universities should be funded mainly by governments because higher education benefits "
     "society as a whole, while others argue that students should pay because they gain personally. Discuss "
     "both views and give your own opinion."),
    ("w2_b4_automation_income", "B4", "QT_W2_TWO_PART", "TOPIC_WORK",
     "As machines replace more routine jobs, some people argue that every citizen should receive a basic income "
     "from the state. What problems could automation create for workers, and is a basic income a good "
     "solution?"),
]

# Prompts already in the database (V8 and V10): tier only, the topic is set by V24 (kg/build/ontology_v1.py)
EXISTING = {
    "40000000-0000-0000-0000-000000003001": "B2",  # online learning: discuss both views
    "40000000-0000-0000-0000-000000000001": "B2",  # rural people moving to cities
    "40000000-0000-0000-0000-000000000002": "B4",  # euthanasia
    "40000000-0000-0000-0000-000000000003": "B3",  # young people living alone: reasons + positive or negative
    "40000000-0000-0000-0000-000000000004": "B2",  # imported food: advantages and disadvantages
    "40000000-0000-0000-0000-000000000005": "B3",  # richer but less happy: causes and solutions
    "40000000-0000-0000-0000-000000000006": "B1",  # lack of sleep: everyday health
    "40000000-0000-0000-0000-000000000007": "B3",  # freshwater demand: global causes and solutions
    "40000000-0000-0000-0000-000000000008": "B2",  # group activities or alone: discuss both views
    "40000000-0000-0000-0000-000000000009": "B2",  # holidays at home or abroad
    "40000000-0000-0000-0000-000000000010": "B1",  # online shopping: positive or negative
    "40000000-0000-0000-0000-000000000011": "B3",  # falling birth rates: problems and solutions
    "40000000-0000-0000-0000-000000000012": "B3",  # ageing population: discuss both views
    "40000000-0000-0000-0000-000000000013": "B3",  # old buildings demolished: disadvantages and solutions
    "40000000-0000-0000-0000-000000000014": "B1",  # the best manager is warm and friendly
    "40000000-0000-0000-0000-000000000015": "B2",  # plastics and chemicals: reasons and solutions
    "40000000-0000-0000-0000-000000000016": "B4",  # young people in government positions
}

TITLES = {
    "w2_b0_uniform": "School Uniforms", "w2_b0_phone": "Children and Mobile Phones",
    "w2_b0_sport": "Sport Every Day", "w2_b0_city_job": "Working in a Big City",
    "w2_b0_bicycle": "Going by Bicycle", "w2_b0_family_dinner": "Family Dinners",
    "w2_b1_social_media": "Social Media", "w2_b1_fast_food": "The Price of Fast Food",
    "w2_b1_gap_year": "A Gap Year", "w2_b1_company_size": "Large or Small Companies",
    "w2_b1_plastic_bags": "Plastic Bags in Shops", "w2_b1_travel_young": "Travelling Before Work",
    "w2_b2_local_language": "English or the Local Language", "w2_b2_youth_crime": "Teenage Crime",
    "w2_b2_home_office": "Working from Home", "w2_b2_screen_time": "Screen Time",
    "w2_b2_online_doctor": "Online Doctors", "w2_b2_life_skills": "Practical Skills at School",
    "w2_b3_wealth_gap": "The Gap Between Rich and Poor", "w2_b3_individual_action": "Who Protects the Environment",
    "w2_b3_global_brands": "International Companies", "w2_b3_prison_terms": "Longer Prison Sentences",
    "w2_b3_child_obesity": "Childhood Obesity", "w2_b3_ai_investment": "Investing in Artificial Intelligence",
    "w2_b4_sentencing": "Crime and Circumstances", "w2_b4_public_health_laws": "Freedom and Public Health",
    "w2_b4_data_privacy": "Personal Data and Free Services",
    "w2_b4_growth_environment": "Growth and the Environment",
    "w2_b4_university_funding": "Who Pays for University", "w2_b4_automation_income": "Automation and Basic Income",
}
