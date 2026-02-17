@echo off
if not exist out mkdir out

echo Compiling...
javac -d out -sourcepath src src/Main.java

if %errorlevel% neq 0 (
    echo Compilation Failed!
    exit /b %errorlevel%
)

echo Compilation Success.
echo Running...
java -cp out Main %*
