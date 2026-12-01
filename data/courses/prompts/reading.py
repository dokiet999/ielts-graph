"""New Reading passages for the tiers the existing passages do not cover (original texts).

The 10 existing passages (data/exercises/reading) are all about 400 words with the same question mix, so they
fit bands 5.5-7.0. These add short passages with simple questions (below 4.0, 4.0-5.0) and long passages with
Not Given and matching headings (7.5+). Same shape as data/exercises/**/*.json.
"""

TFNG = ("Do the following statements agree with the information given in the passage? Choose TRUE if the "
        "statement agrees with the information, FALSE if the statement contradicts the information, or NOT GIVEN "
        "if there is no information on this.")


def mc(text, options, answer, explanation):
    letters = "ABCD"
    return {"type": "MULTIPLE_CHOICE", "text": text, "explanation": explanation,
            "options": [(f"{letters[i]}. {o}", letters[i] == answer) for i, o in enumerate(options)]}


def fill(text, answers, explanation):
    return {"type": "FILL_BLANK", "text": text, "explanation": explanation,
            "options": [(a, True) for a in answers]}


def tf(text, answer, explanation):
    return {"type": "TRUE_FALSE", "text": text, "explanation": explanation,
            "options": [(o, o == answer) for o in ("TRUE", "FALSE", "NOT GIVEN")]}


def match(text, options, answer, explanation):
    return {"type": "MATCHING", "text": text, "explanation": explanation,
            "options": [(o, o == answer) for o in options]}


def group(instruction, *questions):
    return {"instruction": instruction, "questions": list(questions)}


PASSAGES = [
    # ------------------------------------------------------------------ below 4.0
    {
        "key": "reading_b0_library", "tier": "B0", "topic": "TOPIC_EDUCATION",
        "title": "Reading - The New Library in Greenfield",
        "passage_title": "The New Library in Greenfield",
        "paragraphs": [
            "Greenfield is a small town with about twelve thousand people. Last year, the town opened a new "
            "library next to the train station. The old library was small and dark, and it had only one room.",
            "The new library has three floors. On the first floor there are books for children and a small "
            "café. The second floor has books for adults and twenty computers. The third floor is a quiet room "
            "for students.",
            "The library is open from nine in the morning to eight in the evening. It is closed on Mondays. "
            "Anyone who lives in the town can borrow up to six books for three weeks. It is free to join.",
            "Every Saturday morning, a teacher reads stories to young children. Many parents bring their "
            "children, and the room is often full. The library also has English classes for adults on "
            "Wednesday evenings.",
            "Most people in Greenfield are happy with the new library. One student said, \"Now I have a good "
            "place to study after school.\"",
        ],
        "groups": [
            group("Choose the correct letter, A, B or C.",
                  mc("Where is the new library?", ["next to the school", "next to the train station",
                                                   "in the town park"], "B",
                     "Paragraph 1: the town opened a new library next to the train station."),
                  mc("What is on the first floor?", ["computers and a quiet room", "books for adults",
                                                     "books for children and a café"], "C",
                     "Paragraph 2: on the first floor there are books for children and a small café."),
                  mc("When is the library closed?", ["on Mondays", "on Saturdays", "on Wednesday evenings"], "A",
                     "Paragraph 3: it is closed on Mondays."),
                  mc("Who goes to the story time on Saturday?", ["students", "young children and parents",
                                                                 "adults learning English"], "B",
                     "Paragraph 4: a teacher reads stories to young children; many parents bring their children.")),
            group("Complete the sentences below. Write ONE WORD AND/OR A NUMBER from the passage for each answer.",
                  fill("The old library had only one ______.", ["room"],
                       "Paragraph 1: it had only one room."),
                  fill("The second floor has twenty ______.", ["computers"],
                       "Paragraph 2: the second floor has books for adults and twenty computers."),
                  fill("People can borrow up to ______ books.", ["six", "6"],
                       "Paragraph 3: borrow up to six books for three weeks."),
                  fill("English classes for adults are on ______ evenings.", ["Wednesday"],
                       "Paragraph 4: English classes for adults on Wednesday evenings.")),
        ],
    },
    {
        "key": "reading_b0_market", "tier": "B0", "topic": "TOPIC_HEALTH",
        "title": "Reading - A Weekend Farmers' Market",
        "passage_title": "A Weekend Farmers' Market",
        "paragraphs": [
            "Every Sunday, farmers from the villages near Riverton bring their food to a market in the town "
            "square. The market starts at seven o'clock in the morning and finishes at one o'clock.",
            "There are about forty stalls. Most of them sell fruit and vegetables, but you can also buy bread, "
            "cheese, eggs and honey. All the food comes from farms less than fifty kilometres away.",
            "The food at the market is often a little more expensive than in the supermarket. However, many "
            "people say it is fresher and tastes better. They also like to talk to the farmers and ask how the "
            "food was grown.",
            "The market is busy, so it is a good idea to arrive early. There is no car park in the square, but "
            "there is a bus every fifteen minutes from the station. Many families also come by bicycle.",
            "In summer, there is music in the square, and children can try fruit for free.",
        ],
        "groups": [
            group("Choose the correct letter, A, B or C.",
                  mc("When does the market finish?", ["at seven o'clock", "at one o'clock", "in the evening"], "B",
                     "Paragraph 1: it finishes at one o'clock."),
                  mc("What do most stalls sell?", ["bread and cheese", "fruit and vegetables", "eggs and honey"], "B",
                     "Paragraph 2: most of them sell fruit and vegetables."),
                  mc("Why do many people like the food at the market?", ["It is cheaper.", "It is fresher.",
                                                                         "It comes from other countries."], "B",
                     "Paragraph 3: many people say it is fresher and tastes better."),
                  mc("What can children do in summer?", ["listen to music and try fruit", "work on a stall",
                                                         "ride a bicycle in the square"], "A",
                     "Paragraph 5: there is music, and children can try fruit for free.")),
            group("Complete the sentences below. Write ONE WORD AND/OR A NUMBER from the passage for each answer.",
                  fill("The market is held in the town ______.", ["square"],
                       "Paragraph 1: a market in the town square."),
                  fill("There are about ______ stalls.", ["forty", "40"],
                       "Paragraph 2: there are about forty stalls."),
                  fill("All the food comes from farms less than ______ kilometres away.", ["fifty", "50"],
                       "Paragraph 2: farms less than fifty kilometres away."),
                  fill("There is a ______ every fifteen minutes from the station.", ["bus"],
                       "Paragraph 4: there is a bus every fifteen minutes from the station.")),
        ],
    },

    # ------------------------------------------------------------------ 4.0-5.0
    {
        "key": "reading_b1_trees", "tier": "B1", "topic": "TOPIC_ENVIRONMENT",
        "title": "Reading - Why Cities Are Planting More Trees",
        "passage_title": "Why Cities Are Planting More Trees",
        "paragraphs": [
            "In many cities around the world, local governments are planting thousands of new trees. Paris, "
            "Melbourne and Milan have all promised to make their streets much greener over the next ten years. "
            "But why are trees so important in a modern city?",
            "The main reason is heat. Roads and buildings absorb the sun's energy during the day and release it "
            "at night, so city centres can be several degrees warmer than the countryside. Trees help by giving "
            "shade and by releasing water from their leaves, which cools the air around them. Studies in "
            "Melbourne found that streets with many trees were up to four degrees cooler on hot afternoons.",
            "Trees also make the air cleaner. Their leaves catch small pieces of dust and smoke from traffic. "
            "In addition, trees reduce flooding, because their roots help rainwater to go into the ground "
            "instead of running along the streets. Some cities have found that this is cheaper than building "
            "new drains under the roads.",
            "There are benefits for people's health as well. Doctors have noticed that people who live near "
            "parks and green streets often walk more and feel less stressed. Some hospitals now put trees and "
            "gardens around their buildings for this reason.",
            "However, planting trees in cities is not easy. Young trees need a lot of water in their first "
            "years, and their roots can damage pipes under the road. For this reason, city planners must "
            "choose the right type of tree for each street. Narrow streets need small trees, while wide roads "
            "and parks can have large ones. Many cities also ask people who live nearby to help by watering "
            "young trees in the summer.",
        ],
        "groups": [
            group(TFNG,
                  tf("Paris, Melbourne and Milan plan to plant more trees.", "TRUE",
                     "Paragraph 1: Paris, Melbourne and Milan have all promised to make their streets greener."),
                  tf("City centres are usually cooler than the countryside at night.", "FALSE",
                     "Paragraph 2: city centres can be several degrees warmer than the countryside."),
                  tf("Melbourne has planted more trees than any other city.", "NOT GIVEN",
                     "Paragraph 2 gives a study in Melbourne but does not compare the number of trees."),
                  tf("Tree roots can cause problems for pipes.", "TRUE",
                     "Paragraph 5: their roots can damage pipes under the road.")),
            group("Complete the sentences below. Choose ONE WORD ONLY from the passage for each answer.",
                  fill("Trees cool the air by giving shade and releasing ______ from their leaves.", ["water"],
                       "Paragraph 2: releasing water from their leaves."),
                  fill("The leaves of trees catch dust and ______ from traffic.", ["smoke"],
                       "Paragraph 3: small pieces of dust and smoke from traffic."),
                  fill("Some ______ put trees and gardens around their buildings.", ["hospitals"],
                       "Paragraph 4: some hospitals now put trees and gardens around their buildings.")),
            group("Choose the correct letter, A, B, C or D.",
                  mc("According to the passage, how much cooler were streets with many trees?",
                     ["one degree", "two degrees", "up to four degrees", "ten degrees"], "C",
                     "Paragraph 2: up to four degrees cooler on hot afternoons."),
                  mc("How do trees reduce flooding?",
                     ["by using all the rainwater", "by helping rainwater go into the ground",
                      "by protecting roads from the sun", "by blocking water from the river"], "B",
                     "Paragraph 3: roots help rainwater to go into the ground."),
                  mc("What must city planners do?",
                     ["plant trees only in parks", "water trees every day",
                      "choose the right type of tree for each street", "remove old pipes"], "C",
                     "Paragraph 5: planners must choose the right type of tree for each street.")),
        ],
    },
    {
        "key": "reading_b1_scooters", "tier": "B1", "topic": "TOPIC_TECHNOLOGY",
        "title": "Reading - The Rise of Electric Scooters",
        "passage_title": "The Rise of Electric Scooters",
        "paragraphs": [
            "Ten years ago, electric scooters were rare. Today, in hundreds of cities, people can rent one with "
            "a mobile phone app, ride it for a short journey and leave it on the pavement for the next user. "
            "The first large rental company started in California in 2017, and the idea spread quickly to Europe "
            "and Asia.",
            "Supporters say that scooters are a cheap and convenient way to travel short distances. A journey "
            "of two or three kilometres often takes less time by scooter than by bus, because riders do not "
            "have to wait or follow a fixed route. Scooters also produce no smoke, so some cities hope they "
            "will reduce the number of cars in the centre.",
            "However, scooters have caused new problems. Many riders do not wear helmets, and hospitals in "
            "several cities have reported more accidents. Pedestrians complain that scooters are left in the "
            "middle of the pavement, which is dangerous for elderly and blind people.",
            "There are also questions about the environment. Early scooters often broke after only a few months, "
            "and making a new scooter and its battery uses a lot of energy. Newer models are stronger and can "
            "be used for several years.",
            "Cities have reacted in different ways. Paris banned rental scooters in 2023 after a public vote, "
            "while other cities have created special parking areas and lowered the speed limit to twenty "
            "kilometres per hour. Some companies now ask riders to take a photo of the scooter when they park "
            "it, to show that it is not blocking the pavement. It is still too early to say which of these "
            "rules works best.",
        ],
        "groups": [
            group(TFNG,
                  tf("Users can rent scooters with a mobile phone app.", "TRUE",
                     "Paragraph 1: people can rent one with a mobile phone app."),
                  tf("The first large rental company started in Asia.", "FALSE",
                     "Paragraph 1: it started in California and spread to Europe and Asia."),
                  tf("Scooters are more popular with students than with workers.", "NOT GIVEN",
                     "The passage does not say which groups use scooters most."),
                  tf("Newer scooters last longer than early ones.", "TRUE",
                     "Paragraph 4: newer models are stronger and can be used for several years.")),
            group("Complete the sentences below. Choose ONE WORD ONLY from the passage for each answer.",
                  fill("Many scooter riders do not wear ______.", ["helmets"],
                       "Paragraph 3: many riders do not wear helmets."),
                  fill("Scooters left on the pavement are dangerous for elderly and ______ people.", ["blind"],
                       "Paragraph 3: dangerous for elderly and blind people."),
                  fill("Making a scooter and its ______ uses a lot of energy.", ["battery"],
                       "Paragraph 4: making a new scooter and its battery uses a lot of energy.")),
            group("Choose the correct letter, A, B, C or D.",
                  mc("Why can a short journey be faster by scooter than by bus?",
                     ["Scooters are faster than buses.", "Riders do not have to wait or follow a route.",
                      "Buses are not allowed in the centre.", "Scooters can use the motorway."], "B",
                     "Paragraph 2: riders do not have to wait or follow a fixed route."),
                  mc("What happened in Paris in 2023?",
                     ["Rental scooters were banned.", "A new scooter company started.",
                      "Special parking areas were built.", "The speed limit was raised."], "A",
                     "Paragraph 5: Paris banned rental scooters in 2023 after a public vote."),
                  mc("What speed limit have some cities introduced?",
                     ["ten km/h", "fifteen km/h", "twenty km/h", "thirty km/h"], "C",
                     "Paragraph 5: lowered the speed limit to twenty kilometres per hour.")),
        ],
    },

    # ------------------------------------------------------------------ 7.5+
    {
        "key": "reading_b4_choice", "tier": "B4", "topic": "TOPIC_SOCIETY",
        "title": "Reading - The Burden of Choice",
        "passage_title": "The Burden of Choice",
        "labelled": True,
        "paragraphs": [
            "It is widely assumed that the more options people have, the better off they are. Markets in "
            "wealthy economies have embraced this assumption with enthusiasm: a typical supermarket now stocks "
            "tens of thousands of products, and online retailers offer millions. The same logic has been "
            "applied well beyond shopping, to pension plans, health insurance, schools and even dating, where "
            "the promise of a wider range of alternatives is presented as an unqualified benefit. Yet a body of "
            "research that began to accumulate in the late 1990s suggests that the relationship between choice "
            "and well-being is considerably less straightforward than economic theory once implied.",
            "The most frequently cited study involved a display of jams in an upmarket food store. On some days "
            "shoppers were offered twenty-four varieties to sample; on others, only six. The larger display "
            "attracted more visitors, but those who saw the smaller selection were roughly ten times as likely "
            "to make a purchase. The researchers concluded that an abundance of options, while initially "
            "appealing, could make deciding so effortful that many people preferred not to decide at all. The "
            "finding was striking precisely because it ran against intuition, and it was quickly taken up in "
            "business books and newspaper columns, often in a simplified form that its authors had not "
            "intended.",
            "Subsequent work proposed several mechanisms behind this effect. One is the cost of comparison: "
            "evaluating each additional option consumes time and attention, resources that are finite. Another "
            "is anticipated regret. When alternatives are plentiful, it becomes easier to imagine that a better "
            "one was available, so satisfaction with the chosen item declines even if it is objectively good. "
            "A third mechanism concerns expectations. Extensive choice raises the standard against which the "
            "final outcome is judged, so a result that would once have pleased now merely disappoints.",
            "Not all researchers, however, have accepted these conclusions. A large review published in 2010 "
            "combined the results of some fifty experiments and found that, on average, the effect of the "
            "number of options on people's decisions was close to zero. Some studies reproduced the jam "
            "findings; others found the opposite, with larger assortments leading to more purchases. The "
            "authors argued that the effect appears only under specific conditions, for instance when options "
            "are difficult to compare or when people lack clear preferences beforehand. Experts who know "
            "exactly what they want, by contrast, tend to benefit from a larger selection, since it increases "
            "the chance that their ideal option is available.",
            "This more cautious interpretation has practical consequences. Rather than simply reducing the "
            "number of options, organisations that design choices may achieve more by structuring them. "
            "Grouping products into a small number of meaningful categories, providing a sensible default, or "
            "allowing people to filter by the features they care about can preserve the benefits of variety "
            "while limiting its burdens. Pension schemes that automatically enrol employees in a balanced fund, "
            "while allowing them to opt out, have raised participation considerably in several countries. Such "
            "defaults are not neutral, however: whoever sets them shapes the outcome for the many people who "
            "never make an active decision, which is why their design has itself become a matter of public "
            "debate.",
            "The debate also raises questions that extend beyond economics. Philosophers have pointed out that "
            "the capacity to choose is valued not only for the outcomes it produces but as an expression of "
            "autonomy. From this perspective, even if more options occasionally make people less satisfied, it "
            "would not follow that someone else should be entitled to narrow them. The challenge, then, is not "
            "to decide how much choice people ought to have, but to help them navigate the choices they already "
            "face.",
        ],
        "groups": [
            group(TFNG,
                  tf("Economic theory once assumed that having more options makes people better off.", "TRUE",
                     "Paragraph A: the relationship is less straightforward than economic theory once implied."),
                  tf("In the jam study, the larger display attracted fewer visitors.", "FALSE",
                     "Paragraph B: the larger display attracted more visitors."),
                  tf("The jam study was repeated in several other countries.", "NOT GIVEN",
                     "Paragraph D says some studies reproduced the findings but not where they were done."),
                  tf("The 2010 review found that the number of options has a strong effect on average.", "FALSE",
                     "Paragraph D: on average the effect was close to zero."),
                  tf("Automatic enrolment in pension schemes has increased participation in some countries.",
                     "TRUE", "Paragraph E: it has raised participation considerably in several countries.")),
            group("The passage has six paragraphs, A-F. Choose the correct heading for paragraphs B-E from the list "
                  "of headings below.",
                  match("Paragraph B", HEADINGS_CHOICE := [
                      "i. Why abundant options can lower satisfaction",
                      "ii. An experiment that challenged a common belief",
                      "iii. Evidence that the effect is far from universal",
                      "iv. Designing choices rather than removing them",
                      "v. The rapid growth of online retailers",
                      "vi. Choice as a value in itself",
                      "vii. How shoppers compare prices"],
                        "ii. An experiment that challenged a common belief",
                        "Paragraph B describes the jam experiment and its surprising result."),
                  match("Paragraph C", HEADINGS_CHOICE, "i. Why abundant options can lower satisfaction",
                        "Paragraph C lists the mechanisms: comparison cost, regret and expectations."),
                  match("Paragraph D", HEADINGS_CHOICE, "iii. Evidence that the effect is far from universal",
                        "Paragraph D reports a review that found the effect only under specific conditions."),
                  match("Paragraph E", HEADINGS_CHOICE, "iv. Designing choices rather than removing them",
                        "Paragraph E recommends structuring options, defaults and filters.")),
            group("Choose the correct letter, A, B, C or D.",
                  mc("What does the writer suggest about anticipated regret?",
                     ["It only affects people who choose poorly.",
                      "It can reduce satisfaction even with a good choice.",
                      "It makes people compare prices more carefully.",
                      "It disappears when there are many options."], "B",
                     "Paragraph C: satisfaction declines even if the chosen item is objectively good."),
                  mc("What is the writer's main conclusion in the last paragraph?",
                     ["Governments should limit the number of products.",
                      "People are happier with fewer choices.",
                      "The aim should be to help people manage their choices.",
                      "Philosophers disagree with economists about markets."], "C",
                     "Paragraph F: the challenge is to help people navigate the choices they already face.")),
            group("Complete the sentences below. Choose NO MORE THAN TWO WORDS from the passage for each answer.",
                  fill("Comparing extra options uses up time and ______, which are limited.", ["attention"],
                       "Paragraph C: evaluating each option consumes time and attention."),
                  fill("Choice may be valued as an expression of ______.", ["autonomy"],
                       "Paragraph F: the capacity to choose is valued as an expression of autonomy.")),
        ],
    },
    {
        "key": "reading_b4_forests", "tier": "B4", "topic": "TOPIC_ENVIRONMENT",
        "title": "Reading - Counting Forests from Space",
        "passage_title": "Counting Forests from Space",
        "labelled": True,
        "paragraphs": [
            "Forests store an enormous quantity of carbon, and how much they hold, and how quickly they lose it, "
            "matters greatly to any estimate of future climate change. For most of the twentieth century, "
            "however, measuring this carbon depended on teams of researchers walking through forest plots, "
            "measuring the trunk of each tree and converting these figures into estimates of weight using "
            "equations derived from trees that had been cut down and weighed. The method is reliable for a single "
            "plot but expensive, slow and difficult to apply in remote regions. A team may need several days to "
            "survey a single hectare of dense tropical forest, and the world's forests cover around four billion "
            "hectares.",
            "Satellites appeared to offer a solution. Since the 1970s, instruments in orbit have recorded the "
            "light reflected by the Earth's surface, allowing scientists to map where forest cover is present or "
            "absent. The difficulty is that a satellite image shows the canopy, the uppermost layer of leaves, "
            "rather than the wood beneath it, and most of a forest's carbon is held in trunks and large "
            "branches. Two forests that look identical from above may differ substantially in the amount of "
            "carbon they contain. A young plantation and an ancient forest can present an equally green and "
            "unbroken surface, even though the older forest may hold several times as much carbon.",
            "A significant advance came with lidar, a technique that measures distance by timing pulses of laser "
            "light. When a laser pulse strikes a forest, part of it reflects from the top of the canopy and part "
            "penetrates to lower layers and the ground. By comparing the return times, researchers can "
            "reconstruct the height and structure of the vegetation. In 2018 a lidar instrument was installed on "
            "the International Space Station, and within a few years it had collected billions of measurements "
            "across the tropics and temperate zones.",
            "Even so, the satellite data cannot stand alone. Converting tree height and structure into carbon "
            "still requires equations, and these must be tested against measurements made on the ground. "
            "Researchers have pointed out that the network of ground plots is unevenly distributed: tropical "
            "Africa, for instance, has far fewer long-term plots than the Amazon, so estimates for African forests "
            "carry wider margins of error. Several international projects are now attempting to fill these "
            "gaps, often by training local researchers to maintain plots over decades. Their value lies partly "
            "in their persistence: a plot measured repeatedly over thirty years reveals not only how much carbon "
            "a forest holds, but how that quantity is changing.",
            "The improved measurements have already altered some conclusions. Earlier estimates assumed that "
            "intact tropical forests were steadily absorbing more carbon than they released. More recent analyses, "
            "combining satellite and ground data, suggest that this capacity peaked in the 1990s in the Amazon "
            "and has since declined, as higher temperatures and droughts kill more trees. African forests appear "
            "to have kept their capacity for longer, though the reasons for the difference remain uncertain. "
            "One possibility is that African forests have experienced less severe drought; another is that their "
            "tree species are better adapted to dry conditions.",
            "Accurate measurement also has economic implications. Under schemes that pay countries or "
            "landowners to keep forests standing, the size of the payment depends on how much carbon is "
            "protected. If the estimates are too generous, the schemes may reward protection that has not "
            "actually occurred; if they are too cautious, they may discourage participation. Better data alone "
            "cannot settle these disputes, but it narrows the range within which they are argued.",
        ],
        "groups": [
            group(TFNG,
                  tf("Ground measurements of forest carbon are reliable for individual plots.", "TRUE",
                     "Paragraph A: the method is reliable for a single plot."),
                  tf("Satellite images show how much wood lies beneath the canopy.", "FALSE",
                     "Paragraph B: an image shows the canopy rather than the wood beneath it."),
                  tf("The lidar instrument on the space station was designed in Europe.", "NOT GIVEN",
                     "Paragraph C says when it was installed, not where it was designed."),
                  tf("Tropical Africa has more long-term ground plots than the Amazon.", "FALSE",
                     "Paragraph D: tropical Africa has far fewer long-term plots than the Amazon."),
                  tf("Scientists fully understand why African forests kept their capacity longer.", "FALSE",
                     "Paragraph E: the reasons for the difference remain uncertain.")),
            group("The passage has six paragraphs, A-F. Choose the correct heading for paragraphs B-E from the list "
                  "of headings below.",
                  match("Paragraph B", HEADINGS_FOREST := [
                      "i. A view from above that misses what matters",
                      "ii. Measuring the shape of the forest with light",
                      "iii. Why ground data are still needed",
                      "iv. A revised picture of the forest carbon sink",
                      "v. The history of the International Space Station",
                      "vi. Paying to keep forests standing",
                      "vii. Training a new generation of foresters"],
                        "i. A view from above that misses what matters",
                        "Paragraph B: images show the canopy, but carbon is held in trunks and branches."),
                  match("Paragraph C", HEADINGS_FOREST, "ii. Measuring the shape of the forest with light",
                        "Paragraph C explains how lidar reconstructs height and structure."),
                  match("Paragraph D", HEADINGS_FOREST, "iii. Why ground data are still needed",
                        "Paragraph D: satellite data must be tested against ground measurements."),
                  match("Paragraph E", HEADINGS_FOREST, "iv. A revised picture of the forest carbon sink",
                        "Paragraph E: new analyses change the earlier conclusion about absorption.")),
            group("Choose the correct letter, A, B, C or D.",
                  mc("Why do estimates for African forests carry wider margins of error?",
                     ["Satellites cannot photograph Africa clearly.", "There are fewer ground plots there.",
                      "African trees are harder to measure.", "Lidar data from Africa were lost."], "B",
                     "Paragraph D: Africa has far fewer long-term plots, so the estimates are less certain."),
                  mc("What does the writer imply about payment schemes in the last paragraph?",
                     ["They should be abandoned until data improve.",
                      "Inaccurate estimates can distort them in either direction.",
                      "They always overpay landowners.",
                      "Better data will end all disagreement about them."], "B",
                     "Paragraph F: estimates that are too generous or too cautious both cause problems.")),
            group("Complete the sentences below. Choose NO MORE THAN TWO WORDS from the passage for each answer.",
                  fill("Lidar measures distance by timing pulses of ______.", ["laser light", "light"],
                       "Paragraph C: timing pulses of laser light."),
                  fill("In the Amazon, the capacity to absorb carbon peaked in the ______.", ["1990s"],
                       "Paragraph E: this capacity peaked in the 1990s in the Amazon.")),
        ],
    },
]
