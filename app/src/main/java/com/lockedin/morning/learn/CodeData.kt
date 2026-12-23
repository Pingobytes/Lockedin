package com.lockedin.morning.learn

/** The puzzles. ": " = what the program must do. "= " = the right answer, "~ " = a wrong one (⏎ = a new line). "> 3|text" = line 3 is wrong, and the text is the repair. "+ " = a line that does not belong. "! " = why. */
internal object CodeData {
    const val TEXT = """
# names|Names and print|Give a value a name
@print
x = 4
y = x + 1
print(y)
= 5
~ 4
~ x + 1
~ y
! y gets the value of x + 1. x is 4, so y is 5.
@print
a = 10
b = a
a = 3
print(b)
= 10
~ 3
~ a
~ 13
! b got the value that a had at that moment. When a changes later, b stays 10.
@print
apples = 3
apples = apples + 2
print(apples)
= 5
~ 3
~ 2
~ apples + 2
! Python works out the right side first: 3 + 2. Then the name apples gets the new value.
@print
print("2 + 3")
print(2 + 3)
= 2 + 3⏎5
~ 5⏎5
~ 2 + 3⏎2 + 3
~ 5⏎2 + 3
! Text in quotes prints as it is. Without quotes, Python does the sum.
@bug
: It must print the total price: 12.
price = 4
number = 3
total = price + number
print(total)
> 3|total = price * number
! 3 things of 4 each cost 4 * 3. The sign + gives 7.
@order
: Swap the two names, then print "2 1".
a = 1
b = 2
keep = a
a = b
b = keep
print(a, b)
! Without “keep”, the first value is lost as soon as a gets a new one.
@bug
: It must print "Hello Sam".
name = "Sam"
print("Hello", "name")
> 2|print("Hello", name)
! In quotes, name is only a word. Without quotes, it is the value Sam.
# numbers|Numbers|Whole parts, rests and powers
@print
print(17 // 5)
print(17 % 5)
= 3⏎2
~ 3.4⏎2
~ 3⏎5
~ 2⏎3
! 5 goes into 17 three times: // gives 3. The rest is 2: % gives 2.
@print
print(8 / 2)
= 4.0
~ 4
~ 16
~ 8 / 2
! One / always gives a number with a point, even if the result is whole.
@print
print(2 + 3 * 4)
= 14
~ 20
~ 24
~ 234
! Times comes before plus, as in maths. For 20, write (2 + 3) * 4.
@print
print(2 ** 3)
= 8
~ 6
~ 5
~ 23
! ** means “to the power of”: 2 × 2 × 2 = 8.
@print
n = 7
print(n % 2 == 0)
= False
~ True
~ 1
~ 0
! The rest of 7 divided by 2 is 1, not 0. This is how a program finds out if a number is even.
@bug
: It must print the average of 4, 6 and 8: 6.0.
a = 4
b = 6
c = 8
print(a + b + c / 3)
> 4|print((a + b + c) / 3)
! Without brackets, only c is divided by 3.
@order
: Turn 200 minutes into hours and minutes. Print "3 h 20 min".
minutes = 200
hours = minutes // 60
rest = minutes % 60
print(hours, "h", rest, "min")
+ hours = minutes / 60
! // gives the whole hours. % gives the minutes that are left.
# text|Text|Letters, places and parts
@print
word = "cat"
print(word[0])
print(word[2])
= c⏎t
~ c⏎a
~ a⏎t
~ ca⏎at
! Python counts from 0. So word[0] is the first letter and word[2] the third.
@print
print("3" + "4")
= 34
~ 7
~ 3 + 4
~ 12
! These are texts, not numbers. + puts texts one after the other.
@print
word = "planet"
print(word[1:4])
= lan
~ lane
~ pla
~ plan
! It starts at place 1 and stops before place 4: l, a, n.
@print
print("ha" * 3)
= hahaha
~ ha3
~ ha ha ha
~ ha * 3
! Text times a number repeats the text, with no space between.
@print
name = "anna"
name.upper()
print(name)
= anna
~ ANNA
~ Anna
~ upper
! upper() makes a new text and does not change the old one. To keep it: name = name.upper().
@bug
: It must print the last letter: "n".
word = "Python"
last = word[len(word)]
print(last)
> 2|last = word[len(word) - 1]
! Python has 6 letters, at the places 0 to 5. Place 6 does not exist. word[-1] works too.
@order
: Print the word backwards: "god".
word = "dog"
back = ""
for letter in word:
    back = letter + back
print(back)
+     back = back + letter
! Each new letter goes in front of the letters that are there already.
# if|If and else|The program makes a choice
@print
age = 15
if age >= 18:
    print("adult")
else:
    print("child")
= child
~ adult
~ adult⏎child
~ 15
! 15 >= 18 is False. So Python skips the first part and does the “else” part.
@print
x = 7
if x > 5:
    print("A")
if x > 6:
    print("B")
= A⏎B
~ A
~ B
~ AB
! These are two separate questions. Both are True, so both lines print.
@print
x = 7
if x > 5:
    print("A")
elif x > 6:
    print("B")
= A
~ B
~ A⏎B
~ C
! Python looks at “elif” only if the “if” above is False. Here it was True.
@print
rain = True
cold = False
if rain and cold:
    print("Coat")
elif rain or cold:
    print("Jacket")
else:
    print("T-shirt")
= Jacket
~ Coat
~ T-shirt
~ Coat⏎Jacket
! “and” needs both. “or” needs only one of them.
@print
n = 3
if n > 5:
    print("big")
print("done")
= done
~ big⏎done
~ big
~ 3
! The last line has no spaces at the start, so it is not a part of the “if”. It always runs.
@bug
: For 75 points it must print "pass". You need 50.
points = 75
if points < 50:
    print("pass")
else:
    print("try again")
> 2|if points >= 50:
! The question was the wrong way round.
@order
: Print the grade for 82 points: "B".
points = 82
if points >= 90:
    print("A")
elif points >= 80:
    print("B")
else:
    print("C")
! The highest limit comes first. If 80 came first, nobody could get an A.
# for|For loops|Do it again and again
@print
for i in range(3):
    print(i)
= 0⏎1⏎2
~ 1⏎2⏎3
~ 0⏎1⏎2⏎3
~ 3
! range(3) gives 0, 1 and 2. It starts at 0 and stops before 3.
@print
total = 0
for n in [2, 4, 6]:
    total = total + n
print(total)
= 12
~ 6
~ 2⏎6⏎12
~ 246
! total grows on each turn: 2, then 6, then 12. The print is after the loop, so it prints one time.
@print
for i in range(2, 6):
    print(i, end=" ")
= 2 3 4 5
~ 2 3 4 5 6
~ 3 4 5
~ 2 6
! It starts at 2 and stops before 6. end=" " puts a space in place of a new line.
@print
for letter in "hey":
    print(letter + "!")
= h!⏎e!⏎y!
~ hey!
~ h!e!y!
~ letter!
! A loop can go through a text, one letter after the other.
@print
for a in range(2):
    for b in range(2):
        print(a, b)
= 0 0⏎0 1⏎1 0⏎1 1
~ 0 0⏎1 1
~ 0 1⏎0 1
~ 1 1⏎1 2⏎2 1⏎2 2
! For each turn of the outer loop, the inner loop does all of its turns.
@bug
: It must print the numbers 1 to 5.
for n in range(1, 5):
    print(n)
> 1|for n in range(1, 6):
! range stops one before the end. For 5 to be in it, the end must be 6.
@order
: Print the five times table up to 15: 5, 10, 15.
for n in range(1, 4):
    answer = n * 5
    print(answer)
+ for n in range(1, 3):
! range(1, 4) gives 1, 2 and 3.
# while|While loops|Go on until something changes
@print
n = 3
while n > 0:
    print(n)
    n = n - 1
print("Go!")
= 3⏎2⏎1⏎Go!
~ 3⏎2⏎1⏎0⏎Go!
~ 2⏎1⏎0⏎Go!
~ 3⏎Go!
! When n is 0, n > 0 is False. So 0 does not print.
@print
n = 1
while n < 20:
    n = n * 3
print(n)
= 27
~ 9
~ 20
~ 18
! n is 1, 3, 9, 27. Python only asks the question at the top of the loop, and 9 is still under 20.
@print
n = 0
while True:
    n = n + 2
    if n > 5:
        break
print(n)
= 6
~ 5
~ 4
~ 8
! “break” ends the loop at once. n is 2, 4, 6, and 6 is the first one over 5.
@print
n = 0
while n < 5:
    n = n + 1
    if n == 3:
        continue
    print(n, end=" ")
= 1 2 4 5
~ 1 2
~ 1 2 3 4 5
~ 3
! “continue” skips the rest of this turn. Only the 3 does not print.
@bug
: It must print 1, 2 and 3. But it never stops.
n = 1
while n <= 3:
    print(n)
    n + 1
> 4|    n = n + 1
! n + 1 works out a number, but nobody keeps it. So n stays 1 for ever.
@order
: Save 30 each week. Print how many weeks you need for 100: 4.
money = 0
weeks = 0
while money < 100:
    money = money + 30
    weeks = weeks + 1
print(weeks)
! After 3 weeks you have 90. After 4 weeks you have 120, and the loop ends.
@bug
: It must print how many digits 5823 has: 4.
n = 5823
digits = 0
while n > 0:
    n = n // 100
    digits = digits + 1
print(digits)
> 4|    n = n // 10
! n // 10 takes away one digit. n // 100 takes away two.
# lists|Lists|Many values in one place
@print
pets = ["cat", "dog", "fish"]
print(pets[1])
= dog
~ cat
~ fish
~ pets[1]
! The first place in a list is 0. So place 1 is the second thing.
@print
a = [1, 2]
b = a
b.append(3)
print(a)
= [1, 2, 3]
~ [1, 2]
~ [3]
~ [1, 2, [3]]
! a and b are two names for the same list. For a real copy, write b = a.copy().
@print
n = [5, 2, 9]
n.sort()
print(n[0], n[-1])
= 2 9
~ 5 9
~ 9 2
~ 2 5
! sort() puts the list in order: 2, 5, 9. Place -1 is the last one.
@print
n = [1, 2, 3, 4]
print(n[:2])
print(len(n))
= [1, 2]⏎4
~ [1, 2, 3]⏎4
~ [3, 4]⏎4
~ [1, 2]⏎2
! n[:2] stops before place 2. It makes a new list, so n still has 4 numbers.
@print
n = [1, 2, 3]
print([x * 2 for x in n])
= [2, 4, 6]
~ [1, 2, 3, 1, 2, 3]
~ 12
~ [1, 4, 9]
! It makes a new list: x * 2 for each x in the old one.
@bug
: It must print the biggest number: 8.
numbers = [3, 8, 5]
biggest = numbers[0]
for n in numbers:
    if n < biggest:
        biggest = n
print(biggest)
> 4|    if n > biggest:
! With <, it finds the smallest number.
@order
: Make a list with only the even numbers. Print [4, 6].
numbers = [3, 4, 6, 9]
even = []
for n in numbers:
    if n % 2 == 0:
        even.append(n)
print(even)
! The empty list comes before the loop. Else it would be empty again on each turn.
# functions|Functions|Your own commands
@print
def double(n):
    return n * 2

print(double(4) + 1)
= 9
~ 8
~ 10
~ 41
! double(4) gives back 8. Then Python adds 1.
@print
def hello():
    print("Hi")

print("Start")
hello()
= Start⏎Hi
~ Hi⏎Start
~ Hi⏎Start⏎Hi
~ Start
! “def” only keeps the function for later. It runs when you write hello().
@print
def add(a, b):
    a + b

print(add(2, 3))
= None
~ 5
~ 2 + 3
~ a + b
! The function has no “return”, so it gives back None: nothing.
@print
x = 1

def change():
    x = 5

change()
print(x)
= 1
~ 5
~ 6
~ None
! The x in the function is another x. It is gone when the function ends.
@print
def test(n):
    if n > 0:
        return "plus"
    return "not plus"

print(test(3))
= plus
~ not plus
~ plus⏎not plus
~ 3
! “return” ends the function at once. Python does not come to the last line of it.
@bug
: It must print the area of a room of 3 by 4: 12.
def area(wide, long):
    size = wide * long
    print(size)

room = area(3, 4)
print("Area:", room)
> 3|    return size
! The function prints the size, but it does not give it back. So room is None.
@order
: Write a function that says if a number is even. Print "True".
def even(n):
    rest = n % 2
    return rest == 0
print(even(10))
! First you make the function, then you use it.
# dicts|Dictionaries|Look up a value by its name
@print
ages = {"Ann": 12, "Ben": 15}
print(ages["Ben"])
= 15
~ Ben
~ 12
~ Ben: 15
! You give the key, "Ben". You get its value, 15.
@print
ages = {"Ann": 12}
ages["Ann"] = 13
ages["Eva"] = 9
print(len(ages))
= 2
~ 1
~ 3
~ 22
! A key can be there only one time. "Ann" gets a new value, and "Eva" is new.
@print
stock = {"pen": 3}
print(stock.get("ruler", 0))
= 0
~ 3
~ None
~ ruler
! There is no "ruler", so get() gives the second value: 0. With stock["ruler"] you get an error.
@print
points = {"a": 1, "b": 2}
for x in points:
    print(x)
= a⏎b
~ 1⏎2
~ a 1⏎b 2
~ 0⏎1
! A loop through a dictionary gives the keys. For both, write: for k, v in points.items().
@print
d = {"x": 5}
print("x" in d, 5 in d)
= True False
~ True True
~ False True
~ 5 False
! “in” looks only at the keys, not at the values.
@order
: Count the letters of "noon". Print {'n': 2, 'o': 2}.
count = {}
for letter in "noon":
    if letter not in count:
        count[letter] = 0
    count[letter] += 1
print(count)
! A new letter starts at 0. Then each letter adds 1.
@bug
: It must print the price of 2 teas: 6.
prices = {"tea": 3, "cake": 5}
order = "cake"
number = 2
print(prices[order] * number)
> 2|order = "tea"
! The sum is right, but it looks up the wrong key.
# famous|Famous programs|What each coder writes one time
@order
: FizzBuzz for 1 to 5. Print 1, 2, Fizz, 4, Buzz.
for n in range(1, 6):
    if n % 3 == 0:
        print("Fizz")
    elif n % 5 == 0:
        print("Buzz")
    else:
        print(n)
! If you can divide n by 3, print Fizz. If you can divide it by 5, print Buzz.
@print
a = 0
b = 1
for i in range(6):
    print(a, end=" ")
    a, b = b, a + b
= 0 1 1 2 3 5
~ 1 2 3 4 5 6
~ 0 1 2 3 4 5
~ 1 1 2 3 5 8
! These are the Fibonacci numbers: each one is the sum of the two before it.
@bug
: It must say if 7 is a prime number: True.
def prime(n):
    for d in range(1, n):
        if n % d == 0:
            return False
    return True

print(prime(7))
> 2|    for d in range(2, n):
! You can divide each number by 1. So the test must start at 2.
@print
def fact(n):
    if n == 1:
        return 1
    return n * fact(n - 1)

print(fact(4))
= 24
~ 10
~ 4
~ 12
! The function uses itself: 4 × 3 × 2 × 1. The “if” makes sure that it stops.
@order
: Is a word the same backwards? Print "True".
word = "level"
back = word[::-1]
print(word == back)
+ back = word[-1]
! [::-1] reads the text from the end to the start. [-1] gives only the last letter.
@print
n = 6
steps = 0
while n != 1:
    if n % 2 == 0:
        n = n // 2
    else:
        n = 3 * n + 1
    steps += 1
print(steps)
= 8
~ 6
~ 3
~ 1
! 6, 3, 10, 5, 16, 8, 4, 2, 1. Nobody knows yet if each number comes to 1: this is the Collatz problem.
@bug
: Sort the list. It must print [1, 2, 3].
n = [3, 1, 2]
for turn in range(2):
    for i in range(2):
        if n[i] > n[i + 1]:
            n[i] = n[i + 1]
print(n)
> 5|            n[i], n[i + 1] = n[i + 1], n[i]
! To swap, both places must change at the same time. Else one number is lost. This is bubble sort.
"""
}
